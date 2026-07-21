package com.example.ictopms.data.repository

import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.model.DeviceLock
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AssetRepository {
    private val assetsRef = FirebaseModule.assetsCollection

    suspend fun getAllAssets(): List<Asset> {
        return try {
            assetsRef.orderBy("createdAt", Query.Direction.DESCENDING).get().await()
                .documents.mapNotNull { it.toAsset() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getAsset(id: String): Asset? {
        return try {
            val doc = assetsRef.document(id).get().await()
            doc.toAsset()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getAssetByField(field: String, value: String): Asset? {
        return try {
            val docs = assetsRef.whereEqualTo(field, value).limit(1).get().await()
            docs.documents.firstOrNull()?.toAsset()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveAsset(asset: Asset): Boolean {
        return try {
            val id = asset.id.ifEmpty {
                val count = assetsRef.get().await().size() + 1
                count.toString().padStart(3, '0')
            }
            assetsRef.document(id).set(asset.copy(id = id, updatedAt = System.currentTimeMillis())).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun deleteAsset(id: String): Boolean {
        return try {
            assetsRef.document(id).delete().await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun lockDevice(assetId: String, uid: String, name: String): Boolean {
        return try {
            val lock = DeviceLock(uid = uid, name = name, lockedAt = System.currentTimeMillis())
            assetsRef.document(assetId).update("deviceLock", lock).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun unlockDevice(assetId: String): Boolean {
        return try {
            assetsRef.document(assetId).update("deviceLock", null).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun updateAssetStatus(assetId: String, status: String) {
        try {
            assetsRef.document(assetId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to System.currentTimeMillis()
                )
            ).await()
        } catch (_: Exception) {}
    }

    suspend fun updatePmDates(assetId: String, lastPmDate: Long, nextPmDue: Long) {
        try {
            assetsRef.document(assetId).update(
                mapOf(
                    "lastPmDate" to lastPmDate,
                    "nextPmDue" to nextPmDue,
                    "status" to "ok",
                    "updatedAt" to System.currentTimeMillis()
                )
            ).await()
        } catch (_: Exception) {}
    }

    suspend fun getNextSequence(office: String): Int {
        return try {
            val docs = assetsRef.whereEqualTo("office", office).get().await()
            docs.size() + 1
        } catch (e: Exception) {
            1
        }
    }

    fun generatePmCode(assetId: String, sequence: Int): String {
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
        return "$assetId-$dateStr-${sequence.toString().padStart(2, '0')}"
    }

    fun calculateNextPmDate(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.MONTH, 3)
        return cal.timeInMillis
    }

    private fun DocumentSnapshot.toAsset(): Asset? {
        return try {
            val d = this.data ?: return null
            Asset(
                id = d["id"] as? String ?: this.id,
                qrFormat = d["qr_format"] as? String ?: "app",
                itemId = d["item_id"] as? String ?: "",
                model = d["model"] as? String ?: "",
                brand = d["brand"] as? String ?: "",
                cpu = d["cpu"] as? String ?: "",
                issuedTo = d["issued_to"] as? String ?: "",
                article = d["article"] as? String ?: "",
                propertyNo = d["property_no"] as? String ?: "",
                equipmentType = d["equipment_type"] as? String ?: "",
                office = d["office"] as? String ?: "ICTO",
                location = d["location"] as? String ?: "",
                endUser = d["end_user"] as? String ?: "",
                serialNumber = d["serial_number"] as? String ?: "",
                unitCost = d["unit_cost"] as? Double ?: 0.0,
                dateAcquired = d["date_acquired"] as? Long ?: 0L,
                fundSource = d["fund_source"] as? String ?: "",
                dateRegistered = d["date_registered"] as? Long ?: 0L,
                lastPmDate = d["last_pm_date"] as? Long ?: 0L,
                nextPmDue = d["next_pm_due"] as? Long ?: 0L,
                status = d["status"] as? String ?: "ok",
                createdAt = d["created_at"] as? Long ?: 0L,
                updatedAt = d["updated_at"] as? Long ?: 0L
            )
        } catch (e: Exception) {
            null
        }
    }
}
