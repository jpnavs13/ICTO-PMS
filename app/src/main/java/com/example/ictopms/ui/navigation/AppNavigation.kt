package com.example.ictopms.ui.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Dashboard : Screen("dashboard")
    data object Scanner : Screen("scanner")
    data object AssetForm : Screen("asset_form?assetId={assetId}&prefillData={prefillData}") {
        fun createRoute(assetId: String? = null, prefillData: String? = null) =
            "asset_form?assetId=${Uri.encode(assetId ?: "")}&prefillData=${Uri.encode(prefillData ?: "")}"
    }
    data object Inventory : Screen("inventory")
    data object AssetDetail : Screen("asset_detail/{assetId}") {
        fun createRoute(assetId: String) = "asset_detail/${Uri.encode(assetId)}"
    }
    data object PMChecklist : Screen("pm_checklist/{assetId}?recordId={recordId}") {
        fun createRoute(assetId: String, recordId: String = "") =
            "pm_checklist/${Uri.encode(assetId)}?recordId=${Uri.encode(recordId)}"
    }
    data object Camera : Screen("camera")
    data object PMRecordDetail : Screen("pm_record_detail/{recordId}") {
        fun createRoute(recordId: String) = "pm_record_detail/${Uri.encode(recordId)}"
    }
    data object PrinterSetup : Screen("printer_setup")
    data object PrintPreview : Screen("print_preview/{assetId}") {
        fun createRoute(assetId: String) = "print_preview/${Uri.encode(assetId)}"
    }
    data object BatchPrint : Screen("batch_print")
    data object PDFViewer : Screen("pdf_viewer/{recordId}") {
        fun createRoute(recordId: String) = "pdf_viewer/${Uri.encode(recordId)}"
    }
    data object UserManagement : Screen("user_management")
    data object Settings : Screen("settings")
    data object BackupExport : Screen("backup_export")
}
