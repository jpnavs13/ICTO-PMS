package com.example.ictopms.data.model

import com.google.firebase.firestore.PropertyName

data class PMTask(
    @get:PropertyName("category") @set:PropertyName("category") var category: String = "",
    @get:PropertyName("task") @set:PropertyName("task") var task: String = "",
    @get:PropertyName("status") @set:PropertyName("status") var status: String = "ok"
)

data class PMPhoto(
    @get:PropertyName("uri") @set:PropertyName("uri") var uri: String = "",
    @get:PropertyName("caption") @set:PropertyName("caption") var caption: String = "",
    @get:PropertyName("storage_url") @set:PropertyName("storage_url") var storageUrl: String = "",
    @get:PropertyName("uploaded") @set:PropertyName("uploaded") var uploaded: Boolean = false,
    @get:PropertyName("timestamp") @set:PropertyName("timestamp") var timestamp: Long = System.currentTimeMillis()
)

data class PMRecord(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("asset_id") @set:PropertyName("asset_id") var assetId: String = "",
    @get:PropertyName("pm_code") @set:PropertyName("pm_code") var pmCode: String = "",
    @get:PropertyName("technician_id") @set:PropertyName("technician_id") var technicianId: String = "",
    @get:PropertyName("technician_name") @set:PropertyName("technician_name") var technicianName: String = "",
    @get:PropertyName("designation") @set:PropertyName("designation") var designation: String = "",
    @get:PropertyName("date") @set:PropertyName("date") var date: Long = System.currentTimeMillis(),
    @get:PropertyName("status") @set:PropertyName("status") var status: String = "draft",
    @get:PropertyName("tasks") @set:PropertyName("tasks") var tasks: List<PMTask> = emptyList(),
    @get:PropertyName("findings") @set:PropertyName("findings") var findings: String = "",
    @get:PropertyName("signature") @set:PropertyName("signature") var signature: String = "",
    @get:PropertyName("photos") @set:PropertyName("photos") var photos: List<PMPhoto> = emptyList(),
    @get:PropertyName("created_at") @set:PropertyName("created_at") var createdAt: Long = System.currentTimeMillis(),
    @get:PropertyName("updated_at") @set:PropertyName("updated_at") var updatedAt: Long = System.currentTimeMillis()
)

enum class RecordStatus(val label: String) {
    DRAFT("draft"),
    COMPLETED("completed");

    companion object {
        fun fromString(s: String): RecordStatus =
            entries.find { it.label == s } ?: DRAFT
    }
}
