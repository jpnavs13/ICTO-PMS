package com.example.ictopms.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ictopms.data.model.PMPhoto
import com.example.ictopms.data.model.PMTask
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PMChecklistScreen(
    tasks: List<PMTask>,
    findings: String,
    signature: String,
    photos: List<PMPhoto>,
    isSaving: Boolean,
    recordStatus: String,
    onTaskStatusChange: (Int, String) -> Unit,
    onFindingsChange: (String) -> Unit,
    onSignatureChange: (String) -> Unit,
    onAddPhoto: () -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onSaveDraft: () -> Unit,
    onComplete: () -> Unit,
    onBack: () -> Unit
) {
    val isCompleted = recordStatus == "completed"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PM Checklist") },
                navigationIcon = { IconButton(onClick = onBack) { Text("<") } }
            )
        },
        bottomBar = {
            if (!isCompleted) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSaveDraft,
                            modifier = Modifier.weight(1f),
                            enabled = !isSaving
                        ) { Text("Save Draft") }
                        Button(
                            onClick = onComplete,
                            modifier = Modifier.weight(1f),
                            enabled = !isSaving
                        ) {
                            if (isSaving) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            else Text("Complete")
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text("Inspection Tasks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            var currentCategory = ""
            itemsIndexed(tasks) { index, task ->
                if (task.category != currentCategory) {
                    currentCategory = task.category
                    Text(
                        task.category,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                TaskRow(
                    task = task,
                    index = index,
                    enabled = !isCompleted,
                    onStatusChange = { status -> onTaskStatusChange(index, status) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Findings & Recommendations", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = findings,
                    onValueChange = onFindingsChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    placeholder = { Text("Enter findings...") },
                    enabled = !isCompleted
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Photos", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                if (!isCompleted) {
                    OutlinedButton(onClick = onAddPhoto) {
                        Icon(Icons.Default.CameraAlt, null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Photo")
                    }
                }
                photos.forEachIndexed { i, photo ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Image, null, modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(photo.caption.ifBlank { "Photo " }, modifier = Modifier.weight(1f))
                            if (!isCompleted) {
                                IconButton(onClick = { onRemovePhoto(i) }) {
                                    Icon(Icons.Default.Close, "Remove")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Signature", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                if (signature.isNotBlank()) {
                    Card(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                        Box(modifier = Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                            Text("Signature captured (base64)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else if (!isCompleted) {
                    OutlinedButton(onClick = { onSignatureChange("sample_signature_data") }) {
                        Icon(Icons.Default.Edit, null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sign")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun TaskRow(task: PMTask, index: Int, enabled: Boolean, onStatusChange: (String) -> Unit) {
    val statusOptions = listOf("ok", "repair", "na")
    val statusColors = mapOf("ok" to MaterialTheme.colorScheme.primary, "repair" to MaterialTheme.colorScheme.error, "na" to MaterialTheme.colorScheme.outline)

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(task.task, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            if (enabled) {
                statusOptions.forEach { status ->
                    val isSelected = task.status == status
                    val color = statusColors[status] ?: MaterialTheme.colorScheme.primary
                    FilterChip(
                        selected = isSelected,
                        onClick = { onStatusChange(status) },
                        label = { Text(status.uppercase(), style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color.copy(alpha = 0.2f),
                            selectedLabelColor = color
                        ),
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            } else {
                Surface(
                    color = (statusColors[task.status] ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.15f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        task.status.uppercase(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColors[task.status] ?: MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
