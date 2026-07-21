package com.example.ictopms.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    onScanned: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var scannedCode by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }

    // Initialize the Google Code Scanner
    val scanner = remember { GmsBarcodeScanning.getClient(context) }

    // Automatically trigger scanner when entering the screen
    LaunchedEffect(Unit) {
        try {
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    barcode.rawValue?.let { onScanned(it) }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(context, "Scanner failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
                .addOnCanceledListener {
                    // If user cancels, we might want to stay on screen or go back
                    // For now, let's just let them stay on the manual entry screen
                }
        } catch (e: Exception) {
            Toast.makeText(context, "Could not start scanner", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("QR Scanner") },
                navigationIcon = { IconButton(onClick = onBack) { Text("<") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Google Code Scanner", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("The scanner should open automatically.", fontSize = 14.sp)
                    Text("If it doesn't, use the manual entry below.", fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = {
                        scanner.startScan()
                            .addOnSuccessListener { barcode ->
                                barcode.rawValue?.let { onScanned(it) }
                            }
                    }) {
                        Text("Open Scanner Again")
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 3.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Manual Entry", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = scannedCode,
                        onValueChange = { scannedCode = it },
                        label = { Text("Property No. / Serial No.") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (scannedCode.isNotBlank()) {
                                isProcessing = true
                                onScanned(scannedCode)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = scannedCode.isNotBlank() && !isProcessing
                    ) {
                        Text("Process Manually")
                    }
                }
            }
        }
    }
}
