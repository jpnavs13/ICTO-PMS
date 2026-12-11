package com.example.ictopms.data.repository

import android.util.Log
import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.firebase.awaitOfflineSafe
import com.example.ictopms.data.model.AuditLog

class AuditRepository {
    private val auditLogsRef = FirebaseModule.auditLogsCollection

    suspend fun log(
        action: String,
        entityType: String,
        entityId: String,
        userId: String,
        userName: String,
        changes: Map<String, Map<String, Any?>> = emptyMap()
    ) {
        if (userId.isBlank()) return
        try {
            val docRef = auditLogsRef.document()
            val entry = AuditLog(
                id = docRef.id,
                userId = userId,
                userName = userName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                changes = changes
            )
            docRef.set(entry).awaitOfflineSafe()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to write audit log ($action $entityType/$entityId)", e)
        }
    }

    companion object {
        private const val TAG = "AuditRepository"
    }
}
