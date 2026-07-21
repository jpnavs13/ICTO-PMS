package com.example.ictopms.ui.navigation

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Dashboard : Screen("dashboard")
    data object Scanner : Screen("scanner")
    data object AssetForm : Screen("asset_form?assetId={assetId}&prefillData={prefillData}") {
        fun createRoute(assetId: String? = null, prefillData: String? = null) =
            "asset_form?assetId=${assetId ?: ""}&prefillData=${prefillData ?: ""}"
    }
    data object Inventory : Screen("inventory")
    data object AssetDetail : Screen("asset_detail/{assetId}") {
        fun createRoute(assetId: String) = "asset_detail/$assetId"
    }
    data object PMChecklist : Screen("pm_checklist/{assetId}/{recordId}") {
        fun createRoute(assetId: String, recordId: String) = "pm_checklist/$assetId/$recordId"
    }
    data object PMRecordDetail : Screen("pm_record_detail/{recordId}") {
        fun createRoute(recordId: String) = "pm_record_detail/$recordId"
    }
    data object PrinterSetup : Screen("printer_setup")
    data object PrintPreview : Screen("print_preview/{assetId}") {
        fun createRoute(assetId: String) = "print_preview/$assetId"
    }
    data object PDFViewer : Screen("pdf_viewer/{recordId}") {
        fun createRoute(recordId: String) = "pdf_viewer/$recordId"
    }
    data object UserManagement : Screen("user_management")
    data object Settings : Screen("settings")
    data object BackupExport : Screen("backup_export")
}
