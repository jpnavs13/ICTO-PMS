package com.example.ictopms.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.storage.FirebaseStorage

object FirebaseModule {
    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }
    val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    val usersCollection get() = db.collection("users")
    val assetsCollection get() = db.collection("assets")
    val pmRecordsCollection get() = db.collection("pm_records")
    val auditLogsCollection get() = db.collection("audit_logs")
}
