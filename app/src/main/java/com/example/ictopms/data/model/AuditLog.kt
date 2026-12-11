package com.example.ictopms.data.model

import com.google.firebase.firestore.PropertyName

data class AuditLog(
    @get:PropertyName("id") @set:PropertyName("id") var id: String = "",
    @get:PropertyName("user_id") @set:PropertyName("user_id") var userId: String = "",
    @get:PropertyName("user_name") @set:PropertyName("user_name") var userName: String = "",
    @get:PropertyName("action") @set:PropertyName("action") var action: String = "",
    @get:PropertyName("entity_type") @set:PropertyName("entity_type") var entityType: String = "",
    @get:PropertyName("entity_id") @set:PropertyName("entity_id") var entityId: String = "",
    @get:PropertyName("changes") @set:PropertyName("changes") var changes: Map<String, Map<String, Any?>> = emptyMap(),
    @get:PropertyName("timestamp") @set:PropertyName("timestamp") var timestamp: Long = System.currentTimeMillis()
)
