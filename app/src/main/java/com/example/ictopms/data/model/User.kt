package com.example.ictopms.data.model

import com.google.firebase.firestore.PropertyName

data class User(
    @get:PropertyName("uid") @set:PropertyName("uid") var uid: String = "",
    @get:PropertyName("name") @set:PropertyName("name") var name: String = "",
    @get:PropertyName("role") @set:PropertyName("role") var role: String = "technician",
    @get:PropertyName("designation") @set:PropertyName("designation") var designation: String = "",
    @get:PropertyName("office") @set:PropertyName("office") var office: String = "ICTO",
    @get:PropertyName("email") @set:PropertyName("email") var email: String = "",
    @get:PropertyName("created_at") @set:PropertyName("created_at") var createdAt: Long = System.currentTimeMillis(),
    @get:PropertyName("created_by") @set:PropertyName("created_by") var createdBy: String = ""
)
