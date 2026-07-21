package com.example.ictopms.data.model

data class User(
    val uid: String = "",
    val name: String = "",
    val role: String = "technician",
    val designation: String = "",
    val office: String = "ICTO",
    val email: String = "",
    val pin: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val createdBy: String = ""
)
