package com.pymentor.ai.ui.screens.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pymentor.ai.core.common.Formatters
import com.pymentor.ai.feature.projects.ProjectItem
import com.pymentor.ai.feature.projects.ProjectTemplate
import com.pymentor.ai.ui.components.*
import com.pymentor.ai.ui.theme.*

@Composable
fun ProjectListScreen(
    projects: List<ProjectItem>,
    onSelectProject: (String) -> Unit,
    onCreateProject: (name: String, template: ProjectTemplate) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var projectToDelete by remember { mutableStateOf<ProjectItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PyBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "LOCAL PROJECTS",
                    style = PyTypography.headlineMedium,
                    color = PyTextPrimary
                )
                Text(
                    text = "SANDBOXED PYTHON WORKSPACES",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            PyButton(
                text = "New",
                onClick = { showNewProjectDialog = true },
                icon = Icons.Default.Add
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (projects.isEmpty()) {
            InstrumentCard(
                modifier = Modifier.fillMaxWidth(),
                sectionTitle = "NO PROJECTS",
                statusDotColor = PyTextMuted
            ) {
                Text(
                    text = "Create a local Python project from scratch or choose a starter template.",
                    style = PyTypography.bodyMedium,
                    color = PyTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                PyButton(
                    text = "Create First Project",
                    onClick = { showNewProjectDialog = true },
                    icon = Icons.Default.Add
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = com.pymentor.ai.ui.components.LocalFloatingBottomNavHeight.current),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(projects, key = { it.metadata.id }) { item ->
                    ProjectCard(
                        item = item,
                        onClick = { onSelectProject(item.metadata.id) },
                        onDelete = { projectToDelete = item }
                    )
                }
            }
        }

        if (showNewProjectDialog) {
            NewProjectModal(
                onDismiss = { showNewProjectDialog = false },
                onCreate = { name, template ->
                    onCreateProject(name, template)
                    showNewProjectDialog = false
                }
            )
        }

        if (projectToDelete != null) {
            AlertDialog(
                containerColor = PyCardBackground,
                onDismissRequest = { projectToDelete = null },
                title = { Text("DELETE PROJECT?", style = PyTypography.headlineMedium) },
                text = { Text("Delete '${projectToDelete?.metadata?.name}'? This cannot be undone.", style = PyTypography.bodyMedium) },
                confirmButton = {
                    PyButton(
                        text = "Delete",
                        onClick = {
                            projectToDelete?.let { onDeleteProject(it.metadata.id) }
                            projectToDelete = null
                        },
                        isDestructive = true
                    )
                },
                dismissButton = {
                    PyButton(text = "Cancel", onClick = { projectToDelete = null }, isPrimary = false)
                }
            )
        }
    }
}

@Composable
fun ProjectCard(
    item: ProjectItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    InstrumentCard(
        modifier = Modifier.fillMaxWidth(),
        sectionTitle = item.metadata.template.displayName.uppercase(),
        statusDotColor = PySignalOrange,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.metadata.name.uppercase(),
                    style = PyTypography.titleMedium,
                    color = PyTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${item.fileCount} FILES · ${Formatters.formatBytes(item.totalSizeBytes)}",
                    style = PyTypography.labelSmall,
                    color = PyTextSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = PyTextMuted)
            }
        }
    }
}

@Composable
fun NewProjectModal(
    onDismiss: () -> Unit,
    onCreate: (String, ProjectTemplate) -> Unit
) {
    var projectName by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.HELLO_WORLD) }

    AlertDialog(
        containerColor = PyCardBackground,
        onDismissRequest = onDismiss,
        title = { Text("NEW PROJECT", style = PyTypography.headlineMedium) },
        text = {
            Column {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("PROJECT NAME") },
                    placeholder = { Text("e.g. My Calculator") },
                    colors = pyOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "TEMPLATE:", style = PyTypography.labelSmall, color = PyTextSecondary)
                Spacer(modifier = Modifier.height(6.dp))

                ProjectTemplate.values().take(4).forEach { tmpl ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTemplate = tmpl }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = selectedTemplate == tmpl,
                            onClick = { selectedTemplate = tmpl },
                            colors = RadioButtonDefaults.colors(selectedColor = PySignalOrange)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = tmpl.displayName, style = PyTypography.titleMedium, fontSize = 13.sp)
                            Text(text = tmpl.description, style = PyTypography.labelSmall, color = PyTextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            PyButton(
                text = "Create",
                onClick = { onCreate(projectName.ifBlank { "New Project" }, selectedTemplate) }
            )
        },
        dismissButton = {
            PyButton(text = "Cancel", onClick = onDismiss, isPrimary = false)
        }
    )
}
