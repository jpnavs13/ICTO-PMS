package com.example.ictopms.data.model

data class PMTask(
    val category: String = "",
    val task: String = "",
    val status: String = "ok"
)

data class PMPhoto(
    val uri: String = "",
    val caption: String = "",
    val storageUrl: String = "",
    val uploaded: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class PMRecord(
    val id: String = "",
    val assetId: String = "",
    val pmCode: String = "",
    val technicianId: String = "",
    val technicianName: String = "",
    val designation: String = "",
    val date: Long = System.currentTimeMillis(),
    val status: String = "draft",
    val tasks: List<PMTask> = emptyList(),
    val findings: String = "",
    val signature: String = "",
    val photos: List<PMPhoto> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class RecordStatus(val label: String) {
    DRAFT("draft"),
    COMPLETED("completed");

    companion object {
        fun fromString(s: String): RecordStatus =
            entries.find { it.label == s } ?: DRAFT
    }
}
