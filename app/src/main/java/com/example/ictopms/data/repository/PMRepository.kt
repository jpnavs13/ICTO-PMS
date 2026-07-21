package com.example.ictopms.data.repository

import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.model.PMPhoto
import com.example.ictopms.data.model.PMRecord
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class PMRepository {
    private val pmRecordsRef = FirebaseModule.pmRecordsCollection

    suspend fun getRecordsForAsset(assetId: String): List<PMRecord> {
        return try {
            pmRecordsRef
                .whereEqualTo("assetId", assetId)
                .orderBy("date", Query.Direction.DESCENDING)
                .get().await()
                .documents.mapNotNull { it.toPMRecord() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getRecord(id: String): PMRecord? {
        return try {
            val doc = pmRecordsRef.document(id).get().await()
            doc.toPMRecord()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveRecord(record: PMRecord): String? {
        return try {
            val docRef = if (record.id.isEmpty()) {
                pmRecordsRef.document()
            } else {
                pmRecordsRef.document(record.id)
            }
            val updated = record.copy(
                id = docRef.id,
                updatedAt = System.currentTimeMillis()
            )
            docRef.set(updated).await()
            docRef.id
        } catch (e: Exception) {
            null
        }
    }

    suspend fun updateRecordStatus(id: String, status: String) {
        try {
            pmRecordsRef.document(id).update(
                mapOf("status" to status, "updatedAt" to System.currentTimeMillis())
            ).await()
        } catch (_: Exception) {}
    }

    suspend fun deleteRecord(id: String): Boolean {
        return try {
            pmRecordsRef.document(id).delete().await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getDraftRecord(assetId: String, technicianId: String): PMRecord? {
        return try {
            val docs = pmRecordsRef
                .whereEqualTo("assetId", assetId)
                .whereEqualTo("technicianId", technicianId)
                .whereEqualTo("status", "draft")
                .limit(1)
                .get().await()
            docs.documents.firstOrNull()?.toPMRecord()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getRecentRecords(limit: Int = 10): List<PMRecord> {
        return try {
            pmRecordsRef
                .orderBy("date", Query.Direction.DESCENDING)
                .limit(limit.toLong())
                .get().await()
                .documents.mapNotNull { it.toPMRecord() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun DocumentSnapshot.toPMRecord(): PMRecord? {
        return try {
            val d = this.data ?: return null
            @Suppress("UNCHECKED_CAST")
            val tasksRaw = d["tasks"] as? List<Map<String, Any>> ?: emptyList()
            val tasks = tasksRaw.map { map ->
                com.example.ictopms.data.model.PMTask(
                    category = map["category"] as? String ?: "",
                    task = map["task"] as? String ?: "",
                    status = map["status"] as? String ?: "ok"
                )
            }
            @Suppress("UNCHECKED_CAST")
            val photosRaw = d["photos"] as? List<Map<String, Any>> ?: emptyList()
            val photos = photosRaw.map { map ->
                PMPhoto(
                    uri = map["uri"] as? String ?: "",
                    caption = map["caption"] as? String ?: "",
                    storageUrl = map["storage_url"] as? String ?: "",
                    uploaded = map["uploaded"] as? Boolean ?: false,
                    timestamp = map["timestamp"] as? Long ?: 0L
                )
            }
            PMRecord(
                id = d["id"] as? String ?: this.id,
                assetId = d["assetId"] as? String ?: "",
                pmCode = d["pmCode"] as? String ?: "",
                technicianId = d["technicianId"] as? String ?: "",
                technicianName = d["technicianName"] as? String ?: "",
                designation = d["designation"] as? String ?: "",
                date = d["date"] as? Long ?: 0L,
                status = d["status"] as? String ?: "draft",
                tasks = tasks,
                findings = d["findings"] as? String ?: "",
                signature = d["signature"] as? String ?: "",
                photos = photos,
                createdAt = d["createdAt"] as? Long ?: 0L,
                updatedAt = d["updatedAt"] as? Long ?: 0L
            )
        } catch (e: Exception) {
            null
        }
    }
}
