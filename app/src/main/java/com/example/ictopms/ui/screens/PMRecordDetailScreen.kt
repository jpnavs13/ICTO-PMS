package com.example.ictopms.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.util.SignatureCodec
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PMRecordDetailScreen(
    record: PMRecord?,
    onGeneratePdf: () -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PM Record") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onGeneratePdf) { Icon(Icons.Default.PictureAsPdf, "Export PDF") }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (record == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Record not found")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(record.pmCode, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Technician: ${record.technicianName}", style = MaterialTheme.typography.bodyMedium)
                            Text("Designation: ${record.designation}", style = MaterialTheme.typography.bodyMedium)
                            Text("Date: ${dateFormat.format(Date(record.date))}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                color = if (record.status == "completed") MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    record.status.replaceFirstChar { it.uppercase() },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                item {
                    Text("Tasks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                itemsIndexed(record.tasks) { index, task ->
                    val showCategoryHeader = index == 0 || record.tasks[index - 1].category != task.category
                    if (showCategoryHeader) {
                        Text(
                            task.category,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(task.task, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Surface(
                                color = when (task.status) {
                                    "ok" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                    "repair" -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                                },
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    task.status.uppercase(),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (task.status) {
                                        "ok" -> MaterialTheme.colorScheme.primary
                                        "repair" -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                            }
                        }
                    }
                }

                if (record.findings.isNotBlank()) {
                    item {
                        Text("Findings & Recommendations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(record.findings, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (record.signature.isNotBlank()) {
                    item {
                        val signatureBitmap = remember(record.signature) {
                            SignatureCodec.decodeBase64ToBitmap(record.signature)
                        }
                        Text("Signature", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Card(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                            Box(modifier = Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                                if (signatureBitmap != null) {
                                    Image(
                                        bitmap = signatureBitmap.asImageBitmap(),
                                        contentDescription = "Technician Signature",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    Text("Digital Signature", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                if (record.photos.isNotEmpty()) {
                    item {
                        Text("Photos (${record.photos.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(record.photos) { photo ->
                        val imageModel = photo.storageUrl.ifBlank { photo.uri }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (imageModel.isNotBlank()) {
                                    AsyncImage(
                                        model = imageModel,
                                        contentDescription = "PM Photo",
                                        modifier = Modifier.size(60.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Image, null, modifier = Modifier.size(40.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(photo.caption.ifBlank { "Photo" }, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
