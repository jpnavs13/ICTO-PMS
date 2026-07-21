package com.example.ictopms.data.model

data class AuditLog(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val changes: Map<String, Map<String, Any?>> = emptyMap(),
    val timestamp: Long = System.currentTimeMillis()
)
