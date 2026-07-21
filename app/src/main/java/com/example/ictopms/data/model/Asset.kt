package com.example.ictopms.data.model

data class DeviceLock(
    val uid: String = "",
    val name: String = "",
    val lockedAt: Long = 0L
)

data class Asset(
    val id: String = "",
    val qrFormat: String = "app",
    val itemId: String = "",
    val model: String = "",
    val brand: String = "",
    val cpu: String = "",
    val issuedTo: String = "",
    val article: String = "",
    val propertyNo: String = "",
    val equipmentType: String = "",
    val office: String = "ICTO",
    val location: String = "",
    val endUser: String = "",
    val serialNumber: String = "",
    val unitCost: Double = 0.0,
    val dateAcquired: Long = 0L,
    val fundSource: String = "",
    val dateRegistered: Long = System.currentTimeMillis(),
    val lastPmDate: Long = 0L,
    val nextPmDue: Long = 0L,
    val status: String = "ok",
    val deviceLock: DeviceLock? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val pmsCode: String get() = "$office-${id.padStart(3, '0')}"
}

enum class AssetStatus(val label: String) {
    OK("ok"),
    OVERDUE("overdue"),
    DUE_SOON("due_soon");

    companion object {
        fun fromString(s: String): AssetStatus =
            entries.find { it.label == s } ?: OK
    }
}
