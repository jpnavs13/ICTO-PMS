package com.example.ictopms.ui.navigation

import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ictopms.ui.screens.*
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

    val startDestination = if (authState.isLoggedIn) Screen.Dashboard.route else Screen.Login.route

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.Login.route) {
            LoginScreen(
                onLogin = { email, pin -> authViewModel.login(email, pin) },
                isLoading = authState.isLoading,
                error = authState.error
            )
            LaunchedEffect(authState.isLoggedIn) {
                if (authState.isLoggedIn) {
                    assetViewModel.loadAssets()
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            }
        }

        composable(Screen.Dashboard.route) {
            val assets = assetListState.assets
            DashboardScreen(
                totalAssets = assets.size,
                overdueCount = assets.count { it.status == "overdue" },
                dueSoonCount = assets.count { it.status == "due_soon" },
                userName = authState.currentUser?.name ?: "",
                userRole = authState.currentUser?.role ?: "technician",
                onScanQr = { navController.navigate(Screen.Scanner.route) },
                onAddAsset = { navController.navigate(Screen.AssetForm.createRoute()) },
                onViewInventory = { navController.navigate(Screen.Inventory.route) },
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
                        val cleaned = code.trim()
                        navController.navigate(Screen.AssetForm.createRoute(prefillData = cleaned)) {
                            popUpTo(Screen.Scanner.route) { inclusive = true }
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
                if (assetId.isNotBlank()) assetViewModel.loadAsset(assetId)
            }

            AssetFormScreen(
                existingAsset = if (assetId.isNotBlank()) assetDetailState else null,
                prefillData = prefillData.ifBlank { null },
                onSave = { asset ->
                    assetViewModel.saveAsset(asset) {
                        navController.popBackStack()
                    }
                },
                onBack = { navController.popBackStack() },
                isLoading = assetListState.isLoading
            )
        }

        composable(Screen.Inventory.route) {
            LaunchedEffect(Unit) { assetViewModel.loadAssets() }
            InventoryScreen(
                assets = assetListState.filteredAssets,
                searchQuery = assetListState.searchQuery,
                onSearchQueryChange = { assetViewModel.setSearchQuery(it) },
                onAssetClick = { id -> navController.navigate(Screen.AssetDetail.createRoute(id)) },
                onAddClick = { navController.navigate(Screen.AssetForm.createRoute()) },
                onImportClick = { assets -> assetViewModel.importAssets(assets) },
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
            val isLocked = asset?.deviceLock != null
            val lockOwnerName = asset?.deviceLock?.name

            AssetDetailScreen(
                asset = asset,
                pmHistory = pmState.history,
                isLocked = isLocked,
                lockedByName = lockOwnerName,
                currentUserId = currentUser?.uid,
                currentUserName = currentUser?.name,
                onStartPm = {
                    if (asset != null && currentUser != null) {
                        assetViewModel.lockDevice(asset.id, currentUser.uid, currentUser.name)
                        pmViewModel.startNewChecklist(
                            assetId = asset.id,
                            technicianId = currentUser.uid,
                            technicianName = currentUser.name,
                            designation = currentUser.designation
                        )
                        navController.navigate(Screen.PMChecklist.createRoute(asset.id, ""))
                    }
                },
                onEdit = { navController.navigate(Screen.AssetForm.createRoute(assetId = assetId)) },
                onPrint = { navController.navigate(Screen.PrintPreview.createRoute(assetId)) },
                onDelete = {
                    assetViewModel.deleteAsset(assetId)
                    navController.popBackStack()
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
                navArgument("recordId") { type = NavType.StringType }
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
                onTaskStatusChange = { index, status -> pmViewModel.updateTaskStatus(index, status) },
                onFindingsChange = { pmViewModel.updateFindings(it) },
                onSignatureChange = { pmViewModel.updateSignature(it) },
                onAddPhoto = { pmViewModel.addPhoto(com.example.ictopms.data.model.PMPhoto(caption = "Sample photo")) },
                onRemovePhoto = { pmViewModel.removePhoto(it) },
                onSaveDraft = { pmViewModel.saveDraft() },
                onComplete = {
                    pmViewModel.completeChecklist(assetId)
                    assetViewModel.unlockDevice(assetId)
                    assetViewModel.loadAssets()
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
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

        composable(
            route = Screen.PrintPreview.route,
            arguments = listOf(navArgument("assetId") { type = NavType.StringType })
        ) { backStackEntry ->
            val assetId = backStackEntry.arguments?.getString("assetId") ?: return@composable
            PrintPreviewScreen(
                asset = assetDetailState,
                onPrint = { },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PDFViewer.route) {
            PDFViewerScreen(
                onBack = { navController.popBackStack() },
                onShare = { }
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
                onAddTechnician = { user, password -> authViewModel.createUser(user, password) },
                onRemoveTechnician = { },
                onBack = { navController.popBackStack() },
                isAdmin = authState.currentUser?.role == "admin"
            )
        }

        composable(Screen.Settings.route) {
            val user = authState.currentUser
            SettingsScreen(
                userName = user?.name ?: "",
                userDesignation = user?.designation ?: "",
                userOffice = user?.office ?: "ICTO",
                userRole = user?.role ?: "",
                onChangePin = { },
                onPrinterSetup = { navController.navigate(Screen.PrinterSetup.route) },
                onBackupExport = { navController.navigate(Screen.BackupExport.route) },
                onAbout = { },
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
            BackupExportScreen(
                onBack = { navController.popBackStack() },
                onExportCsv = { },
                onExportJson = { },
                onImportJson = { }
            )
        }
    }
}
