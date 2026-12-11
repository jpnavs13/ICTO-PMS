package com.example.ictopms.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ictopms.data.model.Asset
import com.example.ictopms.util.StickerGridPreset
import com.example.ictopms.util.StickerSheetLayout
import com.example.ictopms.util.StickerSheetPdfGenerator
import com.example.ictopms.util.SystemPrintHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchPrintScreen(
    assets: List<Asset>,
    defaultInspectorName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedOffice by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedPreset by remember { mutableStateOf(StickerGridPreset.STANDARD_8) }
    var inspectorName by remember(defaultInspectorName) { mutableStateOf(defaultInspectorName) }

    var isGenerating by remember { mutableStateOf(false) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    val offices = remember(assets) {
        listOf("All") + assets.mapNotNull { it.office.trim().takeIf { o -> o.isNotEmpty() } }
            .distinctBy { it.uppercase() }
            .sorted()
    }

    val visibleAssets = remember(assets, selectedOffice, searchQuery) {
        StickerSheetLayout.filterAssetsByOfficeAndQuery(assets, selectedOffice, searchQuery)
    }

    val selectedAssets = remember(assets, selectedIds) {
        assets.filter { it.id in selectedIds }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (previewFile == null) "Print A4 Sticker Sheet" else "A4 Sticker Sheet Preview",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (previewFile != null) {
                                previewFile = null
                                previewPages = emptyList()
                            } else {
                                onBack()
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                if (previewFile == null) {
                    val pageCount = StickerSheetLayout.pageCount(selectedAssets.size, selectedPreset)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${selectedAssets.size} unit(s) selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (pageCount == 0) "Select assets to build A4 sheet"
                                else "$pageCount A4 page(s) • ${selectedPreset.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                if (selectedAssets.isEmpty()) return@Button
                                scope.launch {
                                    isGenerating = true
                                    try {
                                        val pdf = StickerSheetPdfGenerator.generateStickerSheetPdf(
                                            context = context,
                                            assets = selectedAssets,
                                            preset = selectedPreset,
                                            inspectorName = inspectorName
                                        )
                                        val bitmaps = withContext(Dispatchers.IO) {
                                            renderStickerPages(pdf)
                                        }
                                        previewFile = pdf
                                        previewPages = bitmaps
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            "Failed to generate sheet: ${e.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } finally {
                                        isGenerating = false
                                    }
                                }
                            },
                            enabled = selectedAssets.isNotEmpty() && !isGenerating
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Default.GridView, null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preview A4")
                            }
                        }
                    }
                } else {
                    val activeFile = previewFile!!
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    activeFile
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Sticker Sheet PDF"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                        Button(
                            onClick = {
                                val started = SystemPrintHelper.printPdfFile(
                                    context = context,
                                    pdfFile = activeFile,
                                    jobName = "ICTO_PMS_Stickers_${selectedAssets.size}"
                                )
                                if (!started) {
                                    Toast.makeText(context, "Print service unavailable", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print (A4 / WiFi)")
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (previewFile == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Search & Office Filter Header
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search PMS code, model, serial, user...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Office Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        offices.forEach { office ->
                            FilterChip(
                                selected = selectedOffice.equals(office, ignoreCase = true),
                                onClick = { selectedOffice = office },
                                label = { Text(office) }
                            )
                        }
                    }

                    // Grid Preset Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Layout:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        StickerGridPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { selectedPreset = preset },
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inspectorName,
                        onValueChange = { inspectorName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Inspected By (leave blank for handwritten)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                selectedIds = selectedIds + visibleAssets.map { it.id }
                            },
                            enabled = visibleAssets.isNotEmpty()
                        ) {
                            Text("Select All Visible (${visibleAssets.size})")
                        }
                        TextButton(
                            onClick = { selectedIds = emptySet() },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Text("Clear Selection")
                        }
                    }
                }

                HorizontalDivider()

                if (visibleAssets.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No matching assets", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleAssets, key = { it.id }) { asset ->
                            val isSelected = asset.id in selectedIds
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (isSelected) selectedIds - asset.id else selectedIds + asset.id
                                    },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) selectedIds + asset.id else selectedIds - asset.id
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            asset.pmsCode,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            asset.article.ifBlank { asset.equipmentType } +
                                                if (asset.model.isNotBlank()) " • ${asset.brand} ${asset.model}" else "",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "${asset.office}${if (asset.location.isNotBlank()) " - ${asset.location}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(status = asset.computedStatus)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(previewPages) { bmp ->
                    Card(elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "A4 Sticker Sheet Preview Page",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White),
                            contentScale = ContentScale.FillWidth
                        )
                    }
                }
            }
        }
    }
}

private fun renderStickerPages(file: File): List<Bitmap> {
    val pages = mutableListOf<Bitmap>()
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { renderer ->
            for (i in 0 until renderer.pageCount) {
                renderer.openPage(i).use { page ->
                    val bitmap = Bitmap.createBitmap(
                        page.width * 2,
                        page.height * 2,
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pages.add(bitmap)
                }
            }
        }
    }
    return pages
}
