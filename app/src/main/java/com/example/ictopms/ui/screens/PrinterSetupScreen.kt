package com.example.ictopms.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ictopms.util.PrinterConnection
import com.example.ictopms.util.PrinterManager
import com.example.ictopms.util.PrinterService
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun PrinterSetupScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var savedConnection by remember { mutableStateOf<PrinterConnection?>(null) }
    var wifiIp by remember { mutableStateOf("") }
    var discoveredDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var showBondedDevices by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val current = PrinterManager.getSavedConnection(context)
        savedConnection = current
        if (current is PrinterConnection.Wifi) {
            wifiIp = current.ip
        }
    }

    val bluetoothPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        listOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
    }

    val permissionState = rememberMultiplePermissionsState(bluetoothPermissions)

    fun startDiscovery() {
        if (permissionState.allPermissionsGranted) {
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter
            if (adapter != null && adapter.isEnabled) {
                discoveredDevices = adapter.bondedDevices?.toList() ?: emptyList()
                showBondedDevices = true
                if (discoveredDevices.isEmpty()) {
                    Toast.makeText(context, "No paired Bluetooth printers found", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "Please enable Bluetooth", Toast.LENGTH_SHORT).show()
            }
        } else {
            permissionState.launchMultiplePermissionRequest()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Printer Setup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            savedConnection?.let { active ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Configured Printer", style = MaterialTheme.typography.labelMedium)
                                val label = when (active) {
                                    is PrinterConnection.Bluetooth -> "Bluetooth (${active.address})"
                                    is PrinterConnection.Wifi -> "WiFi (${active.ip}:${active.port})"
                                }
                                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Text("Select Connection Method", style = MaterialTheme.typography.titleMedium)
            }

            item {
                Card(
                    onClick = { startDiscovery() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Bluetooth, null, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bluetooth", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Connect to paired thermal printers",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            if (showBondedDevices) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            null
                        )
                    }
                }
            }

            if (showBondedDevices) {
                items(discoveredDevices, key = { it.address }) { device ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            PrinterManager.saveBluetoothPrinter(context, device.address)
                            savedConnection = PrinterConnection.Bluetooth(device.address)
                            Toast.makeText(
                                context,
                                "Selected: ${device.name ?: device.address}",
                                Toast.LENGTH_SHORT
                            ).show()
                            showBondedDevices = false
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Print, null, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(device.name ?: "Unknown Device", style = MaterialTheme.typography.bodyMedium)
                                Text(device.address, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Wifi, null, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("WiFi (TCP/IP)", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = wifiIp,
                            onValueChange = { wifiIp = it },
                            label = { Text("Printer IP Address") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            isError = wifiIp.isNotBlank() && !PrinterService.isValidIpv4(wifiIp),
                            placeholder = { Text("e.g. 192.168.1.100") }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val trimmedIp = wifiIp.trim()
                                if (PrinterService.isValidIpv4(trimmedIp)) {
                                    PrinterManager.saveWifiPrinter(context, trimmedIp)
                                    savedConnection = PrinterConnection.Wifi(trimmedIp)
                                    Toast.makeText(context, "WiFi Printer Saved", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Enter a valid IPv4 address", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = PrinterService.isValidIpv4(wifiIp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save WiFi Config")
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        val connection = PrinterManager.getSavedConnection(context)
                        if (connection == null) {
                            Toast.makeText(context, "No printer configured", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        scope.launch {
                            isTesting = true
                            val result = PrinterService.printTestPage(context, connection)
                            isTesting = false
                            val msg = if (result.success) {
                                "Test print sent successfully"
                            } else {
                                "Test failed: ${result.error ?: "Unknown error"}"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !isTesting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text("Test Connection")
                    }
                }
            }
        }
    }
}
