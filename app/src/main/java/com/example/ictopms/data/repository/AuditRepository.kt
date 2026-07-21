package com.example.ictopms.data.repository

import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.model.AuditLog

class AuditRepository {
    private val auditLogsRef = FirebaseModule.auditLogsCollection

    suspend fun log(action: String, entityType: String, entityId: String, userId: String, userName: String, changes: Map<String, Map<String, Any?>> = emptyMap()) {
        try {
            val log = AuditLog(
                userId = userId,
                userName = userName,
                action = action,
                entityType = entityType,
                entityId = entityId,
                changes = changes
            )
            auditLogsRef.add(log)
        } catch (_: Exception) {}
    }
}
