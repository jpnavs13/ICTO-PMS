package com.example.ictopms.data.model

import com.google.firebase.firestore.PropertyName

data class DeviceLock(
    @get:PropertyName("uid") @set:PropertyName("uid") var uid: String = "",
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("locked_at") @set:PropertyName("locked_at") var lockedAt: Long = 0L
) {
    fun isExpired(
        nowMillis: Long = System.currentTimeMillis(),
        timeoutMillis: Long = LOCK_TIMEOUT_MILLIS
    ): Boolean = lockedAt <= 0L || (nowMillis - lockedAt) >= timeoutMillis

    companion object {
        const val LOCK_TIMEOUT_MILLIS: Long = 3_600_000L
    }
}

data class Asset(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("qr_format") @set:PropertyName("qr_format") var qrFormat: String = "app",
    @get:PropertyName("item_id") @set:PropertyName("item_id") var itemId: String = "",
    @get:PropertyName("model") @set:PropertyName("model") var model: String = "",
    @get:PropertyName("brand") @set:PropertyName("brand") var brand: String = "",
    @get:PropertyName("cpu") @set:PropertyName("cpu") var cpu: String = "",
    @get:PropertyName("issued_to") @set:PropertyName("issued_to") var issuedTo: String = "",
    @get:PropertyName("article") @set:PropertyName("article") var article: String = "",
    @get:PropertyName("property_no") @set:PropertyName("property_no") var propertyNo: String = "",
    @get:PropertyName("equipment_type") @set:PropertyName("equipment_type") var equipmentType: String = "",
    @get:PropertyName("office") @set:PropertyName("office") var office: String = "ICTO",
    @get:PropertyName("location") @set:PropertyName("location") var location: String = "",
    @get:PropertyName("end_user") @set:PropertyName("end_user") var endUser: String = "",
    @get:PropertyName("serial_number") @set:PropertyName("serial_number") var serialNumber: String = "",
    @get:PropertyName("unit_cost") @set:PropertyName("unit_cost") var unitCost: Double = 0.0,
    @get:PropertyName("date_acquired") @set:PropertyName("date_acquired") var dateAcquired: Long = 0L,
    @get:PropertyName("fund_source") @set:PropertyName("fund_source") var fundSource: String = "",
    @get:PropertyName("date_registered") @set:PropertyName("date_registered") var dateRegistered: Long = System.currentTimeMillis(),
    @get:PropertyName("last_pm_date") @set:PropertyName("last_pm_date") var lastPmDate: Long = 0L,
    @get:PropertyName("next_pm_due") @set:PropertyName("next_pm_due") var nextPmDue: Long = 0L,
    @get:PropertyName("status") @set:PropertyName("status") var status: String = "ok",
    @get:PropertyName("device_lock") @set:PropertyName("device_lock") var deviceLock: DeviceLock? = null,
    @get:PropertyName("created_at") @set:PropertyName("created_at") var createdAt: Long = System.currentTimeMillis(),
    @get:PropertyName("updated_at") @set:PropertyName("updated_at") var updatedAt: Long = System.currentTimeMillis()
) {
    val pmsCode: String get() =
        if (id.contains("-")) id else "${office.ifBlank { "ICTO" }}-${id.padStart(3, '0')}"

    val computedStatus: String get() {
        if (nextPmDue == 0L) return status
        val now = System.currentTimeMillis()
        val diff = nextPmDue - now
        return when {
            diff < 0 -> "overdue"
            diff < (7L * 24 * 60 * 60 * 1000) -> "due_soon" // 1 week
            else -> "ok"
        }
    }

    fun isLockedByOther(
        currentUserId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val lock = deviceLock ?: return false
        return !lock.isExpired(nowMillis) && lock.uid != currentUserId
    }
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
