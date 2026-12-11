package com.example.ictopms.data.repository

import android.net.Uri
import android.util.Log
import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.firebase.awaitOfflineSafe
import com.example.ictopms.data.firebase.getOfflineFirst
import com.example.ictopms.data.model.PMPhoto
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.util.NetworkMonitor
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PMRepository {
    private val pmRecordsRef = FirebaseModule.pmRecordsCollection

    fun allocateRecordId(): String = pmRecordsRef.document().id

    suspend fun getRecordsForAsset(assetId: String): List<PMRecord> {
        if (assetId.isBlank()) return emptyList()
        return try {
            pmRecordsRef
                .whereEqualTo("asset_id", assetId)
                .orderBy("date", Query.Direction.DESCENDING)
                .getOfflineFirst()
                .documents.mapNotNull { it.toPMRecord() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get PM records for asset $assetId", e)
            emptyList()
        }
    }

    suspend fun getAllCompletedRecords(): List<PMRecord> {
        return try {
            pmRecordsRef
                .whereEqualTo("status", "completed")
                .getOfflineFirst()
                .documents.mapNotNull { it.toPMRecord() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load completed PM records", e)
            emptyList()
        }
    }

    suspend fun getRecord(id: String): PMRecord? {
        if (id.isBlank()) return null
        return try {
            val doc = pmRecordsRef.document(id).getOfflineFirst()
            doc.toPMRecord()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get PM record $id", e)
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
            docRef.set(updated).awaitOfflineSafe()
            docRef.id
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save PM record", e)
            null
        }
    }

    suspend fun uploadPendingPhotos(
        assetId: String,
        recordId: String,
        photos: List<PMPhoto>
    ): List<PMPhoto> {
        if (photos.isEmpty() || !NetworkMonitor.lastKnownOnline) return photos
        val storageRef = FirebaseModule.storage.reference
        return photos.mapIndexed { index, photo ->
            if (photo.uploaded && photo.storageUrl.isNotBlank()) {
                photo
            } else if (photo.uri.isBlank()) {
                photo
            } else {
                try {
                    val uri = Uri.parse(photo.uri)
                    val fileUri = if (uri.scheme.isNullOrBlank()) Uri.fromFile(File(photo.uri)) else uri
                    val fileName = fileUri.lastPathSegment?.takeIf { it.isNotBlank() }
                        ?: "photo_${index}_${photo.timestamp}.jpg"
                    val photoRef = storageRef.child("pm_photos/$assetId/$recordId/$fileName")
                    val downloadUrl = withTimeoutOrNull(8_000L) {
                        photoRef.putFile(fileUri).await()
                        photoRef.downloadUrl.await().toString()
                    }
                    if (!downloadUrl.isNullOrBlank()) {
                        photo.copy(storageUrl = downloadUrl, uploaded = true)
                    } else {
                        photo
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Photo upload deferred for ${photo.uri}", e)
                    photo
                }
            }
        }
    }

    suspend fun getDraftRecord(assetId: String, technicianId: String): PMRecord? {
        if (assetId.isBlank() || technicianId.isBlank()) return null
        return try {
            val docs = pmRecordsRef
                .whereEqualTo("asset_id", assetId)
                .whereEqualTo("technician_id", technicianId)
                .whereEqualTo("status", "draft")
                .limit(1)
                .getOfflineFirst()
            docs.documents.firstOrNull()?.toPMRecord()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query draft record for $assetId", e)
            null
        }
    }

    private fun DocumentSnapshot.toPMRecord(): PMRecord? {
        return try {
            this.toObject(PMRecord::class.java)?.apply {
                if (this.id.isEmpty()) this.id = this@toPMRecord.id
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to deserialize PMRecord ${this.id}", e)
            null
        }
    }

    companion object {
        private const val TAG = "PMRepository"

        internal fun countRecordsOnSameDay(records: List<PMRecord>, dayMillis: Long): Int {
            val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
            val targetDay = fmt.format(Date(dayMillis))
            return records.count { fmt.format(Date(it.date)) == targetDay }
        }
    }
}
