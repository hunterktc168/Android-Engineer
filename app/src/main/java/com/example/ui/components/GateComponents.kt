package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GateTemplates
import com.example.data.Project
import com.example.data.ProjectStatus
import com.example.data.ProjectType
import com.example.ui.theme.LocalGateStatusColors
import com.example.ui.theme.MonoBadgeStyle

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MonoBadgeStyle,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun FiveGateProgressBar(
    currentGate: Int,
    status: ProjectStatus,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalGateStatusColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (gate in 1..5) {
            val isCompleted = status == ProjectStatus.COMPLETED || gate < currentGate
            val isCurrent = status != ProjectStatus.COMPLETED && gate == currentGate
            val barColor by animateColorAsState(
                targetValue = when {
                    isCompleted -> statusColors.pass
                    isCurrent -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = spring(),
                label = "gateBarColor"
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "G$gate",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        isCompleted -> statusColors.pass
                        isCurrent -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

fun projectTypeIcon(type: ProjectType): ImageVector = when (type) {
    ProjectType.APP -> Icons.Outlined.Apps
    ProjectType.VILLA -> Icons.Outlined.Apartment
    ProjectType.STARTUP -> Icons.Outlined.RocketLaunch
    ProjectType.CUSTOM -> Icons.Outlined.Tune
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectCard(
    project: Project,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalGateStatusColors.current
    val status = project.statusEnum()
    val type = project.typeEnum()

    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("project_card_${project.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = projectTypeIcon(type),
                                contentDescription = type.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${type.label} • ${project.location}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                val (badgeBg, badgeFg, badgeText) = when (status) {
                    ProjectStatus.COMPLETED -> Triple(
                        statusColors.passContainer,
                        statusColors.pass,
                        "DONE"
                    )
                    ProjectStatus.PAUSED -> Triple(
                        statusColors.reviewContainer,
                        statusColors.review,
                        "PAUSED"
                    )
                    ProjectStatus.ACTIVE -> Triple(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        "GATE ${project.currentGate}/5"
                    )
                }
                StatusPill(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
            }

            Spacer(Modifier.height(14.dp))
            FiveGateProgressBar(currentGate = project.currentGate, status = status)
            Spacer(Modifier.height(12.dp))

            val gateName = GateTemplates.gateNames.getOrElse(project.currentGate - 1) { "Gate" }
            Text(
                text = if (status == ProjectStatus.COMPLETED) {
                    "All 5 gates verified • Ready for final handoff"
                } else {
                    "Current: G${project.currentGate} $gateName"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = project.budget,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = project.timeline,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Group,
                        contentDescription = "Team size",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${project.memberUids.size} member${if (project.memberUids.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewProjectIntakeSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        type: ProjectType,
        location: String,
        budget: String,
        timeline: String,
        builder: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ProjectType.APP) }
    var location by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    var timeline by remember { mutableStateOf("") }
    var builder by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "New Project Intake",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Answer the 5 intake questions to lock your pipeline blueprint and seed Gate 1.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; validationError = null },
                label = { Text("Project Name") },
                placeholder = { Text("e.g. GateLine Mobile or Bali Villa") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("intake_name_input")
            )

            Text(
                text = "1. Type",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProjectType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = projectTypeIcon(type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("intake_type_${type.key}")
                    )
                }
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it; validationError = null },
                label = { Text("2. Location / Target Market") },
                placeholder = { Text("e.g. US Android Play Store, Lisbon") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("intake_location_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it; validationError = null },
                    label = { Text("3. Budget") },
                    placeholder = { Text("e.g. $25k") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("intake_budget_input")
                )
                OutlinedTextField(
                    value = timeline,
                    onValueChange = { timeline = it; validationError = null },
                    label = { Text("4. Timeline") },
                    placeholder = { Text("e.g. 6 weeks") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("intake_timeline_input")
                )
            }

            OutlinedTextField(
                value = builder,
                onValueChange = { builder = it; validationError = null },
                label = { Text("5. Who Builds It") },
                placeholder = { Text("e.g. Internal team, solo, contractors") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("intake_builder_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        when {
                            name.isBlank() -> validationError = "Enter a project name."
                            location.isBlank() -> validationError = "Enter a location or target market."
                            budget.isBlank() -> validationError = "Enter a target budget."
                            timeline.isBlank() -> validationError = "Enter a target timeline."
                            builder.isBlank() -> validationError = "Specify who will build it."
                            else -> onSubmit(
                                name.trim(),
                                selectedType,
                                location.trim(),
                                budget.trim(),
                                timeline.trim(),
                                builder.trim()
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("create_project_submit_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Lock Pipeline & Start Gate 1")
                    }
                }
            }
        }
    }
}
