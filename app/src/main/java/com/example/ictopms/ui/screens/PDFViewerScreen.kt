package com.example.ictopms.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.util.PdfGenerator
import com.example.ictopms.util.SystemPrintHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PDFViewerScreen(
    record: PMRecord?,
    isLoading: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pageBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var renderError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(record?.id, record?.updatedAt) {
        val current = record ?: return@LaunchedEffect
        renderError = null
        try {
            val generated = PdfGenerator.generatePmReport(context, current)
            val rendered = withContext(Dispatchers.IO) {
                renderPdfPages(generated)
            }
            pdfFile = generated
            pageBitmaps = rendered
        } catch (e: Exception) {
            renderError = e.message ?: "Failed to generate PDF"
        }
    }

    fun sharePdf() {
        val file = pdfFile
        if (file == null || !file.exists()) {
            Toast.makeText(context, "PDF not ready yet", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PM Report PDF"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF Report") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val file = pdfFile
                            if (file == null || !file.exists()) {
                                Toast.makeText(context, "PDF not ready yet", Toast.LENGTH_SHORT).show()
                            } else {
                                val ok = SystemPrintHelper.printPdfFile(
                                    context = context,
                                    pdfFile = file,
                                    jobName = "ICTO_PM_${record?.pmCode ?: "Report"}"
                                )
                                if (!ok) {
                                    Toast.makeText(context, "Print service unavailable", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = pdfFile != null
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "Print PDF")
                    }
                    IconButton(onClick = { sharePdf() }, enabled = pdfFile != null) {
                        Icon(Icons.Default.Share, contentDescription = "Share PDF")
                    }
                }
            )
        }
    ) { padding ->
        when {
            isLoading || (record != null && pageBitmaps.isEmpty() && renderError == null) -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            renderError != null || record == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(renderError ?: "Record not found")
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(pageBitmaps) { bmp ->
                        Card(elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF Page",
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
}

private fun renderPdfPages(file: File): List<Bitmap> {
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
