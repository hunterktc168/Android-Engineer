package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.Project
import com.example.ui.components.NewProjectIntakeSheet
import com.example.ui.components.ProjectCard
import com.example.ui.components.StatusPill
import com.example.ui.state.UiState
import com.example.ui.theme.LocalGateStatusColors
import com.example.ui.viewmodel.PipelineEvent
import com.example.ui.viewmodel.PipelineFilter
import com.example.ui.viewmodel.PipelineViewModel
import com.google.firebase.auth.FirebaseUser

private enum class HomeTab(val label: String) {
    PIPELINE("Pipeline"),
    JOIN("Join"),
    ACCOUNT("Account")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PipelineHomeScreen(
    currentUser: FirebaseUser,
    viewModel: PipelineViewModel,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val counts by viewModel.totalCounts.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(HomeTab.PIPELINE) }
    var showIntakeSheet by remember { mutableStateOf(false) }
    var selectedTabletProjectId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PipelineEvent.OpenProject -> {
                    showIntakeSheet = false
                    currentTab = HomeTab.PIPELINE
                    selectedTabletProjectId = event.projectId
                    snackbarHostState.showSnackbar(event.message)
                    onOpenProject(event.projectId)
                }
                is PipelineEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpandedLayout = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            StatusPill(
                                text = "${counts.first} ACTIVE",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isExpandedLayout) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        HomeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val icon = when (tab) {
                                HomeTab.PIPELINE -> if (selected) Icons.Filled.ViewKanban else Icons.Outlined.ViewKanban
                                HomeTab.JOIN -> if (selected) Icons.Filled.GroupAdd else Icons.Outlined.GroupAdd
                                HomeTab.ACCOUNT -> if (selected) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == HomeTab.PIPELINE) {
                    FloatingActionButton(
                        onClick = { showIntakeSheet = true },
                        modifier = Modifier.testTag("new_project_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.new_project)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedLayout) {
                    NavigationRail {
                        HomeTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val icon = when (tab) {
                                HomeTab.PIPELINE -> if (selected) Icons.Filled.ViewKanban else Icons.Outlined.ViewKanban
                                HomeTab.JOIN -> if (selected) Icons.Filled.GroupAdd else Icons.Outlined.GroupAdd
                                HomeTab.ACCOUNT -> if (selected) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                    VerticalDivider()
                }

                when (currentTab) {
                    HomeTab.PIPELINE -> {
                        if (isExpandedLayout) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                PipelineListPane(
                                    projectsState = projectsState,
                                    selectedFilter = selectedFilter,
                                    selectedProjectId = selectedTabletProjectId,
                                    onSelectFilter = viewModel::selectFilter,
                                    onSelectProject = { project -> selectedTabletProjectId = project.id },
                                    onStartIntake = { showIntakeSheet = true },
                                    onGoToJoin = { currentTab = HomeTab.JOIN },
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .fillMaxHeight()
                                )
                                VerticalDivider()
                                Box(
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .fillMaxHeight()
                                ) {
                                    val detailId = selectedTabletProjectId
                                        ?: (projectsState as? UiState.Success)?.data?.firstOrNull()?.id
                                    if (detailId != null) {
                                        ProjectDetailRoute(
                                            projectId = detailId,
                                            currentUserId = currentUser.uid,
                                            onBack = null
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Select or create a project to inspect its 5 gates.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            PipelineListPane(
                                projectsState = projectsState,
                                selectedFilter = selectedFilter,
                                selectedProjectId = null,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectProject = { project -> onOpenProject(project.id) },
                                onStartIntake = { showIntakeSheet = true },
                                onGoToJoin = { currentTab = HomeTab.JOIN },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    HomeTab.JOIN -> {
                        JoinProjectPane(
                            isBusy = isBusy,
                            onJoinCode = viewModel::joinProjectByCode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    HomeTab.ACCOUNT -> {
                        AccountPane(
                            currentUser = currentUser,
                            activeCount = counts.first,
                            completedCount = counts.second,
                            onSignOut = {
                                signOut(credentialManager, scope)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (showIntakeSheet) {
        NewProjectIntakeSheet(
            isBusy = isBusy,
            onDismiss = { showIntakeSheet = false },
            onSubmit = { name, type, location, budget, timeline, builder ->
                viewModel.createProject(name, type, location, budget, timeline, builder)
            }
        )
    }
}

@Composable
private fun PipelineListPane(
    projectsState: UiState<List<Project>>,
    selectedFilter: PipelineFilter,
    selectedProjectId: String?,
    onSelectFilter: (PipelineFilter) -> Unit,
    onSelectProject: (Project) -> Unit,
    onStartIntake: () -> Unit,
    onGoToJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PipelineFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
            }
        }

        when (projectsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = projectsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            is UiState.Success -> {
                if (projectsState.data.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "No Pipeline Projects Yet",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Run a 5-question intake to launch Gate 1 Ideation, or join a teammate's project with an invite code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onStartIntake,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text("Start 5-Gate Intake")
                                }
                                OutlinedButton(
                                    onClick = onGoToJoin,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Text("Join with Invite Code")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(projectsState.data, key = { it.id }) { project ->
                            ProjectCard(
                                project = project,
                                isSelected = project.id == selectedProjectId,
                                onClick = { onSelectProject(project) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JoinProjectPane(
    isBusy: Boolean,
    onJoinCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var code by remember { mutableStateOf("") }
    Box(
        modifier = modifier.padding(20.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Join Shared Pipeline", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Enter the 8-character invite code shared by your project owner to sync into all 5 gates immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(12) },
                    label = { Text("Invite Code") },
                    placeholder = { Text("e.g. X7K9M2PQ") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_invite_input")
                )
                Button(
                    onClick = { onJoinCode(code) },
                    enabled = code.trim().length >= 6 && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("join_project_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.join_project))
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountPane(
    currentUser: FirebaseUser,
    activeCount: Int,
    completedCount: Int,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalGateStatusColors.current
    Box(
        modifier = modifier.padding(20.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = currentUser.displayName ?: "Signed-In Lead",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = currentUser.email ?: currentUser.uid,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = statusColors.pass,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Cloud Firestore Sync Connected",
                        style = MaterialTheme.typography.labelLarge,
                        color = statusColors.pass
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusPill(
                        text = "$activeCount ACTIVE",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    StatusPill(
                        text = "$completedCount COMPLETED",
                        containerColor = statusColors.passContainer,
                        contentColor = statusColors.pass
                    )
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
