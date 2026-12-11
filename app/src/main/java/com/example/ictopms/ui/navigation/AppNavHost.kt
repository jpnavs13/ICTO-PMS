package com.example.ictopms.ui.navigation

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ictopms.ui.screens.*
import com.example.ictopms.util.BackupManager
import com.example.ictopms.util.NetworkMonitor
import com.example.ictopms.util.OfflinePhotoSyncManager
import com.example.ictopms.util.PrinterManager
import com.example.ictopms.util.PrinterService
import com.example.ictopms.util.StickerGridPreset
import com.example.ictopms.util.StickerSheetPdfGenerator
import com.example.ictopms.util.SystemPrintHelper
import com.example.ictopms.viewmodel.AssetViewModel
import com.example.ictopms.viewmodel.AuthViewModel
import com.example.ictopms.viewmodel.PMViewModel

@Composable
fun AppNavHost(
    authViewModel: AuthViewModel = viewModel(),
    assetViewModel: AssetViewModel = viewModel(),
    pmViewModel: PMViewModel = viewModel(),
    navController: NavHostController = rememberNavController()
) {
    val authState by authViewModel.uiState.collectAsState()
    val assetListState by assetViewModel.listState.collectAsState()
    val assetDetailState by assetViewModel.detailState.collectAsState()
    val pmState by pmViewModel.state.collectAsState()
    val context = LocalContext.current
    val appScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        OfflinePhotoSyncManager.init(context)
    }

    val isOnline by remember(context) { NetworkMonitor.observeOnlineStatus(context) }
        .collectAsState(initial = NetworkMonitor.isOnline(context))
    val pendingPhotoRecords by OfflinePhotoSyncManager.pendingCount.collectAsState()
    val isSyncingPhotos by OfflinePhotoSyncManager.isSyncing.collectAsState()

    LaunchedEffect(isOnline, authState.isLoggedIn, pendingPhotoRecords) {
        if (isOnline && authState.isLoggedIn && pendingPhotoRecords > 0) {
            val synced = OfflinePhotoSyncManager.syncPendingPhotos(context)
            if (synced > 0) {
                Toast.makeText(context, "Synced $synced offline photo(s)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (authState.isInitializing) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isOnline || isSyncingPhotos || pendingPhotoRecords > 0) {
            val bgColor = when {
                !isOnline -> Color(0xFFB45309)
                isSyncingPhotos -> MaterialTheme.colorScheme.primary
                else -> Color(0xFF1E40AF)
            }
            val bannerText = when {
                !isOnline -> {
                    if (pendingPhotoRecords > 0) {
                        "Offline Mode — Changes saved locally • $pendingPhotoRecords photo batch(es) queued"
                    } else {
                        "Offline Mode — Changes saved locally"
                    }
                }
                isSyncingPhotos -> "Back online — Syncing queued photos..."
                else -> "$pendingPhotoRecords photo batch(es) pending — Tap to sync now"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bgColor)
                    .statusBarsPadding()
                    .clickable(enabled = isOnline && !isSyncingPhotos && pendingPhotoRecords > 0) {
                        appScope.launch {
                            val synced = OfflinePhotoSyncManager.syncPendingPhotos(context)
                            if (synced > 0) {
                                Toast.makeText(context, "Synced $synced offline photo(s)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (!isOnline) Icons.Default.CloudOff else Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = bannerText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        NavHost(
            navController = navController,
            startDestination = Screen.Login.route,
            modifier = Modifier.weight(1f)
        ) {
        composable(Screen.Login.route) {
            val isLoggedIn = authState.isLoggedIn
            LaunchedEffect(isLoggedIn) {
                if (isLoggedIn) {
                    assetViewModel.loadAssets()
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            }
            
            LoginScreen(
                onLogin = { email, pin -> authViewModel.login(email, pin) },
                isLoading = authState.isLoading,
                error = authState.error
            )
        }

        composable(Screen.Dashboard.route) {
            DashboardScreen(
                totalAssets = assetListState.assets.size,
                overdueCount = assetListState.overdueCount,
                dueSoonCount = assetListState.dueSoonCount,
                userName = authState.currentUser?.name ?: "",
                userRole = authState.currentUser?.role ?: "technician",
                onScanQr = { navController.navigate(Screen.Scanner.route) },
                onAddAsset = { navController.navigate(Screen.AssetForm.createRoute()) },
                onViewInventory = { navController.navigate(Screen.Inventory.route) },
                onBatchPrint = { navController.navigate(Screen.BatchPrint.route) },
                onUserManagement = { navController.navigate(Screen.UserManagement.route) },
                onSettings = { navController.navigate(Screen.Settings.route) },
                onLogout = {
                    authViewModel.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Scanner.route) {
            ScannerScreen(
                onScanned = { code ->
                    if (code.isNotBlank()) {
                        assetViewModel.findAssetByCode(code) { asset ->
                            if (asset != null) {
                                navController.navigate(Screen.AssetDetail.createRoute(asset.id)) {
                                    popUpTo(Screen.Scanner.route) { inclusive = true }
                                }
                            } else {
                                // If not found, use the extracted info to pre-fill the form
                                val info = com.example.ictopms.util.QRParser.parse(code)
                                val prefill = info.extractedPropertyNo ?: info.rawCode
                                navController.navigate(Screen.AssetForm.createRoute(prefillData = prefill)) {
                                    popUpTo(Screen.Scanner.route) { inclusive = true }
                                }
                            }
                        }
                    }
                },
                onBack = { 
                    if (navController.currentDestination?.route == Screen.Scanner.route) {
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(
            route = Screen.AssetForm.route,
            arguments = listOf(
                navArgument("assetId") { type = NavType.StringType; defaultValue = "" },
                navArgument("prefillData") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val assetId = backStackEntry.arguments?.getString("assetId") ?: ""
            val prefillData = backStackEntry.arguments?.getString("prefillData") ?: ""

            LaunchedEffect(assetId) {
                if (assetId.isNotBlank()) {
                    assetViewModel.loadAsset(assetId)
                } else {
                    assetViewModel.clearDetail()
                }
            }

            AssetFormScreen(
                existingAsset = if (assetId.isNotBlank() && assetDetailState?.id == assetId) assetDetailState else null,
                prefillData = prefillData.ifBlank { null },
                onSave = { asset ->
                    val user = authState.currentUser
                    assetViewModel.saveAsset(
                        asset = asset,
                        actingUserId = user?.uid ?: "",
                        actingUserName = user?.name ?: ""
                    ) {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() },
                isLoading = assetListState.isLoading
            )
        }

        composable(Screen.Inventory.route) {
            LaunchedEffect(Unit) { assetViewModel.loadAssets() }
            val currentUser = authState.currentUser
            InventoryScreen(
                assets = assetListState.filteredAssets,
                searchQuery = assetListState.searchQuery,
                onSearchQueryChange = { assetViewModel.setSearchQuery(it) },
                onAssetClick = { id -> navController.navigate(Screen.AssetDetail.createRoute(id)) },
                onAddClick = { navController.navigate(Screen.AssetForm.createRoute()) },
                onImportClick = { assets ->
                    assetViewModel.importAssets(
                        assets = assets,
                        actingUserId = currentUser?.uid ?: "",
                        actingUserName = currentUser?.name ?: ""
                    ) { result ->
                        result
                            .onSuccess { count ->
                                Toast.makeText(context, "Imported $count assets", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { e ->
                                Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                },
                onBatchPrint = { navController.navigate(Screen.BatchPrint.route) },
                onBack = { navController.popBackStack() },
                isLoading = assetListState.isLoading
            )
        }

        composable(
            route = Screen.AssetDetail.route,
            arguments = listOf(navArgument("assetId") { type = NavType.StringType })
        ) { backStackEntry ->
            val assetId = backStackEntry.arguments?.getString("assetId") ?: return@composable

            LaunchedEffect(assetId) {
                assetViewModel.loadAsset(assetId)
                pmViewModel.loadHistory(assetId)
            }

            val currentUser = authState.currentUser
            val asset = assetDetailState
            val isLocked = asset?.isLockedByOther(currentUser?.uid) == true
            val lockOwnerName = asset?.deviceLock?.name

            AssetDetailScreen(
                asset = asset,
                pmHistory = pmState.history,
                isLocked = isLocked,
                lockedByName = lockOwnerName,
                currentUserId = currentUser?.uid,
                currentUserName = currentUser?.name,
                isAdmin = currentUser?.role == "admin",
                onStartPm = {
                    if (asset != null && currentUser != null) {
                        assetViewModel.lockDevice(asset.id, currentUser.uid, currentUser.name)
                        pmViewModel.startNewChecklist(
                            assetId = asset.id,
                            pmsCode = asset.pmsCode,
                            technicianId = currentUser.uid,
                            technicianName = currentUser.name,
                            designation = currentUser.designation
                        )
                        navController.navigate(Screen.PMChecklist.createRoute(asset.id))
                    }
                },
                onForceUnlock = {
                    if (asset != null && currentUser != null) {
                        assetViewModel.unlockDevice(
                            assetId = asset.id,
                            actingUserId = currentUser.uid,
                            actingUserName = currentUser.name,
                            isForceUnlock = true
                        )
                    }
                },
                onEdit = { navController.navigate(Screen.AssetForm.createRoute(assetId = assetId)) },
                onPrint = { navController.navigate(Screen.PrintPreview.createRoute(assetId)) },
                onDelete = {
                    assetViewModel.deleteAsset(
                        id = assetId,
                        actingUserId = currentUser?.uid ?: "",
                        actingUserName = currentUser?.name ?: ""
                    ) {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() },
                onRecordClick = { recordId -> navController.navigate(Screen.PMRecordDetail.createRoute(recordId)) },
                isLoading = asset == null
            )
        }

        composable(
            route = Screen.PMChecklist.route,
            arguments = listOf(
                navArgument("assetId") { type = NavType.StringType },
                navArgument("recordId") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val assetId = backStackEntry.arguments?.getString("assetId") ?: ""
            val recordId = backStackEntry.arguments?.getString("recordId") ?: ""

            LaunchedEffect(recordId) {
                if (recordId.isNotBlank()) pmViewModel.loadExistingChecklist(recordId)
            }

            PMChecklistScreen(
                tasks = pmState.tasks,
                findings = pmState.findings,
                signature = pmState.signature,
                photos = pmState.photos,
                isSaving = pmState.isSaving,
                recordStatus = pmState.record?.status ?: "draft",
                error = pmState.error,
                onTaskStatusChange = { index, status -> pmViewModel.updateTaskStatus(index, status) },
                onFindingsChange = { pmViewModel.updateFindings(it) },
                onSignatureChange = { pmViewModel.updateSignature(it) },
                onAddPhoto = { navController.navigate(Screen.Camera.route) },
                onRemovePhoto = { pmViewModel.removePhoto(it) },
                onSaveDraft = {
                    pmViewModel.saveDraft(
                        onPendingPhotosQueued = { recId ->
                            OfflinePhotoSyncManager.enqueueRecord(context, recId)
                        }
                    )
                },
                onComplete = {
                    pmViewModel.completeChecklist(
                        assetId = assetId,
                        onPendingPhotosQueued = { recId ->
                            OfflinePhotoSyncManager.enqueueRecord(context, recId)
                        }
                    ) {
                        assetViewModel.loadAssets()
                        assetViewModel.loadAsset(assetId)
                        navController.popBackStack()
                    }
                },
                onBack = {
                    if ((pmState.record?.status ?: "draft") != "completed") {
                        assetViewModel.unlockDevice(assetId)
                    }
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Screen.PMRecordDetail.route,
            arguments = listOf(navArgument("recordId") { type = NavType.StringType })
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getString("recordId") ?: return@composable

            LaunchedEffect(recordId) { pmViewModel.loadRecordDetail(recordId) }

            PMRecordDetailScreen(
                record = pmState.record,
                onGeneratePdf = { navController.navigate(Screen.PDFViewer.createRoute(recordId)) },
                onBack = { navController.popBackStack() },
                isLoading = pmState.isLoading
            )
        }

        composable(Screen.Camera.route) {
            CameraScreen(
                onImageCaptured = { uri ->
                    pmViewModel.addPhoto(
                        com.example.ictopms.data.model.PMPhoto(
                            uri = uri.toString(),
                            caption = "Photo taken on ${
                                java.text.SimpleDateFormat(
                                    "yyyy-MM-dd HH:mm",
                                    java.util.Locale.getDefault()
                                ).format(java.util.Date())
                            }"
                        )
                    )
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.PrintPreview.route,
            arguments = listOf(navArgument("assetId") { type = NavType.StringType })
        ) { backStackEntry ->
            val assetId = backStackEntry.arguments?.getString("assetId") ?: return@composable
            val scope = rememberCoroutineScope()

            LaunchedEffect(assetId) {
                assetViewModel.loadAsset(assetId)
            }

            val currentAsset = if (assetDetailState?.id == assetId) assetDetailState else null

            PrintPreviewScreen(
                asset = currentAsset,
                onPrint = {
                    val assetToPrint = currentAsset
                    val connection = PrinterManager.getSavedConnection(context)
                    if (connection != null && assetToPrint != null) {
                        scope.launch {
                            val result = PrinterService.printAssetTag(context, connection, assetToPrint)
                            val msg = if (result.success) {
                                "Print job sent"
                            } else {
                                "Print failed: ${result.error ?: "Unknown error"}"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    } else if (connection == null) {
                        Toast.makeText(context, "Please set up printer first", Toast.LENGTH_SHORT).show()
                    }
                },
                onPrintA4 = {
                    val assetToPrint = currentAsset
                    if (assetToPrint != null) {
                        scope.launch {
                            try {
                                val pdf = StickerSheetPdfGenerator.generateStickerSheetPdf(
                                    context = context,
                                    assets = listOf(assetToPrint),
                                    preset = StickerGridPreset.STANDARD_8,
                                    inspectorName = authState.currentUser?.name ?: ""
                                )
                                val started = SystemPrintHelper.printPdfFile(
                                    context = context,
                                    pdfFile = pdf,
                                    jobName = "ICTO_Tag_${assetToPrint.pmsCode}"
                                )
                                if (!started) {
                                    Toast.makeText(context, "Print service unavailable", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Failed to prepare A4 tag: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.BatchPrint.route) {
            LaunchedEffect(Unit) {
                if (assetListState.assets.isEmpty()) {
                    assetViewModel.loadAssets()
                }
            }
            BatchPrintScreen(
                assets = assetListState.assets,
                defaultInspectorName = authState.currentUser?.name ?: "",
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.PDFViewer.route,
            arguments = listOf(navArgument("recordId") { type = NavType.StringType })
        ) { backStackEntry ->
            val recordId = backStackEntry.arguments?.getString("recordId") ?: return@composable
            LaunchedEffect(recordId) {
                pmViewModel.loadRecordDetail(recordId)
            }
            PDFViewerScreen(
                record = if (pmState.record?.id == recordId) pmState.record else null,
                isLoading = pmState.isLoading,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PrinterSetup.route) {
            PrinterSetupScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.UserManagement.route) {
            LaunchedEffect(Unit) { authViewModel.loadTechnicians() }
            UserManagementScreen(
                technicians = authState.technicians,
                onAddTechnician = { user, pin -> authViewModel.createUser(user, pin) },
                onRemoveTechnician = { uid -> authViewModel.removeTechnician(uid) },
                onBack = { navController.popBackStack() },
                isAdmin = authState.currentUser?.role == "admin",
                error = authState.error
            )
        }

        composable(Screen.Settings.route) {
            val user = authState.currentUser
            SettingsScreen(
                userName = user?.name ?: "",
                userDesignation = user?.designation ?: "",
                userOffice = user?.office ?: "ICTO",
                userRole = user?.role ?: "",
                onChangePin = { currentPin, newPin, onResult ->
                    authViewModel.changePin(currentPin, newPin) { ok, err ->
                        if (ok) {
                            Toast.makeText(context, "PIN updated successfully", Toast.LENGTH_SHORT).show()
                        }
                        onResult(ok, err)
                    }
                },
                onPrinterSetup = { navController.navigate(Screen.PrinterSetup.route) },
                onBackupExport = { navController.navigate(Screen.BackupExport.route) },
                onAbout = { Toast.makeText(context, "ICTO-PMS v1.0", Toast.LENGTH_SHORT).show() },
                onLogout = {
                    authViewModel.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.BackupExport.route) {
            val currentUser = authState.currentUser
            BackupExportScreen(
                onBack = { navController.popBackStack() },
                onGenerateCsv = {
                    BackupManager.exportAssetsToCsv(assetListState.assets)
                },
                onGenerateJson = {
                    val records = pmViewModel.fetchCompletedRecords()
                    BackupManager.exportBackupJson(assetListState.assets, records)
                },
                onParseBackupJson = { json ->
                    BackupManager.parseAssetsFromBackupJson(json)
                },
                onRestoreAssets = { assets ->
                    assetViewModel.importAssets(
                        assets = assets,
                        actingUserId = currentUser?.uid ?: "",
                        actingUserName = currentUser?.name ?: ""
                    ) { result ->
                        result
                            .onSuccess { count ->
                                Toast.makeText(context, "Restored $count assets", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { e ->
                                Toast.makeText(context, "Restore failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                }
            )
        }
    }
    }
}
