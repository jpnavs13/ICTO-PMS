package com.example.ictopms.data.repository

import android.util.Log
import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.firebase.awaitOfflineSafe
import com.example.ictopms.data.firebase.getOfflineFirst
import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.model.DeviceLock
import com.example.ictopms.util.NetworkMonitor
import com.example.ictopms.util.QRParser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AssetRepository {
    private val assetsRef = FirebaseModule.assetsCollection
    private val countersRef = FirebaseModule.db.collection("counters")

    suspend fun getAllAssetsResult(): Result<List<Asset>> {
        return try {
            val list = assetsRef.orderBy("created_at", Query.Direction.DESCENDING)
                .getOfflineFirst()
                .documents.mapNotNull { it.toAsset() }
            Result.success(list)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load assets", e)
            Result.failure(e)
        }
    }

    suspend fun getAllAssets(): List<Asset> = getAllAssetsResult().getOrDefault(emptyList())

    suspend fun getAsset(id: String): Asset? {
        if (id.isBlank()) return null
        return try {
            val doc = assetsRef.document(id).getOfflineFirst()
            if (doc.exists()) doc.toAsset() else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load asset $id", e)
            null
        }
    }

    suspend fun getAssetByField(field: String, value: String): Asset? {
        if (value.isBlank()) return null
        return try {
            val docs = assetsRef.whereEqualTo(field, value).limit(1).getOfflineFirst()
            docs.documents.firstOrNull()?.toAsset()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query asset by $field", e)
            null
        }
    }

    suspend fun getAssetByAnyCode(code: String): Asset? {
        val info = QRParser.parse(code)

        info.extractedId?.let { id ->
            val byId = getAsset(id)
            if (byId != null) return byId
            if (id.contains("-")) {
                val suffix = id.substringAfterLast("-")
                val bySuffix = getAsset(suffix)
                if (bySuffix != null && (info.office == null || bySuffix.office.equals(info.office, ignoreCase = true))) {
                    return bySuffix
                }
            }
        }

        info.itemId?.let { itemId ->
            getAssetByField("item_id", itemId)?.let { return it }
        }

        val propCandidate = info.extractedPropertyNo ?: info.rawCode
        getAssetByField("property_no", propCandidate)?.let { return it }

        val serialCandidate = info.serialNumber ?: info.rawCode
        getAssetByField("serial_number", serialCandidate)?.let { return it }

        return null
    }

    suspend fun saveAssetResult(asset: Asset): Result<String> {
        return try {
            val officeKey = asset.office.trim().ifBlank { "ICTO" }.uppercase(Locale.US)
            val now = System.currentTimeMillis()
            val savedId = if (asset.id.isEmpty()) {
                val onlineTxId = if (NetworkMonitor.lastKnownOnline) {
                    try {
                        val counterDoc = countersRef.document(officeKey)
                        withTimeoutOrNull(2_500L) {
                            FirebaseModule.db.runTransaction { transaction ->
                                val counterSnap = transaction.get(counterDoc)
                                val currentSeq = counterSnap.getLong("seq") ?: 0L
                                val nextSeq = currentSeq + 1L
                                transaction.set(counterDoc, mapOf("seq" to nextSeq, "office" to officeKey))
                                val newId = formatAssetDocId(officeKey, nextSeq)
                                val newAsset = asset.copy(
                                    id = newId,
                                    office = officeKey,
                                    createdAt = if (asset.createdAt > 0L) asset.createdAt else now,
                                    updatedAt = now
                                )
                                transaction.set(assetsRef.document(newId), newAsset)
                                newId
                            }.await()
                        }
                    } catch (e: FirebaseFirestoreException) {
                        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                            e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                            e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                        ) {
                            null
                        } else {
                            throw e
                        }
                    }
                } else {
                    null
                }

                onlineTxId ?: run {
                    val offlineId = formatOfflineAssetDocId(officeKey, now)
                    val newAsset = asset.copy(
                        id = offlineId,
                        office = officeKey,
                        createdAt = if (asset.createdAt > 0L) asset.createdAt else now,
                        updatedAt = now
                    )
                    assetsRef.document(offlineId).set(newAsset).awaitOfflineSafe()
                    offlineId
                }
            } else {
                val updated = asset.copy(office = officeKey, updatedAt = now)
                assetsRef.document(asset.id).set(updated).awaitOfflineSafe()
                asset.id
            }
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save asset", e)
            Result.failure(e)
        }
    }

    suspend fun saveAsset(asset: Asset): Boolean = saveAssetResult(asset).isSuccess

    suspend fun saveAssetsBatch(assets: List<Asset>): Result<Int> {
        if (assets.isEmpty()) return Result.success(0)
        return try {
            var imported = 0
            val byOffice = assets.groupBy { it.office.trim().ifBlank { "ICTO" }.uppercase(Locale.US) }
            for ((officeKey, officeAssets) in byOffice) {
                val counterDoc = countersRef.document(officeKey)
                val startSeq: Long? = if (NetworkMonitor.lastKnownOnline) {
                    try {
                        withTimeoutOrNull(3_000L) {
                            FirebaseModule.db.runTransaction { transaction ->
                                val currentSeq = transaction.get(counterDoc).getLong("seq") ?: 0L
                                val nextEnd = currentSeq + officeAssets.size
                                transaction.set(counterDoc, mapOf("seq" to nextEnd, "office" to officeKey))
                                currentSeq + 1L
                            }.await()
                        }
                    } catch (e: FirebaseFirestoreException) {
                        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                            e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                            e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                        ) {
                            null
                        } else {
                            throw e
                        }
                    }
                } else {
                    null
                }

                val now = System.currentTimeMillis()
                officeAssets.chunked(400).forEachIndexed { chunkIdx, chunk ->
                    val batch = FirebaseModule.db.batch()
                    chunk.forEachIndexed { idx, item ->
                        val itemOffset = (chunkIdx * 400) + idx
                        val id = item.id.ifBlank {
                            if (startSeq != null) {
                                formatAssetDocId(officeKey, startSeq + itemOffset)
                            } else {
                                formatOfflineAssetDocId(officeKey, now + itemOffset, itemOffset)
                            }
                        }
                        val doc = item.copy(
                            id = id,
                            office = officeKey,
                            createdAt = if (item.createdAt > 0L) item.createdAt else now,
                            updatedAt = now
                        )
                        batch.set(assetsRef.document(id), doc)
                        imported++
                    }
                    batch.commit().awaitOfflineSafe()
                }
            }
            Result.success(imported)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to batch import assets", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAsset(id: String): Boolean {
        if (id.isBlank()) return false
        return try {
            assetsRef.document(id).delete().awaitOfflineSafe()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete asset $id", e)
            false
        }
    }

    suspend fun lockDevice(assetId: String, uid: String, name: String): Boolean {
        if (assetId.isBlank() || uid.isBlank()) return false
        return try {
            val docRef = assetsRef.document(assetId)
            val now = System.currentTimeMillis()
            val lock = DeviceLock(uid = uid, name = name, lockedAt = now)

            val txSucceeded = if (NetworkMonitor.lastKnownOnline) {
                try {
                    withTimeoutOrNull(2_500L) {
                        FirebaseModule.db.runTransaction { transaction ->
                            val snapshot = transaction.get(docRef)
                            val existingAsset = snapshot.toObject(Asset::class.java)
                            val existingLock = existingAsset?.deviceLock
                            if (existingLock != null && !existingLock.isExpired(now) && existingLock.uid != uid) {
                                throw IllegalStateException("Asset is currently locked by ${existingLock.name}")
                            }
                            transaction.update(docRef, "device_lock", lock)
                            true
                        }.await()
                    }
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                        e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                        e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                    ) {
                        null
                    } else {
                        throw e
                    }
                }
            } else {
                null
            }

            if (txSucceeded != null) return txSucceeded

            // Offline fallback: validate against cached lock and queue update locally
            val cachedAsset = try {
                docRef.get(Source.CACHE).await().toObject(Asset::class.java)
            } catch (_: Exception) {
                null
            }
            val cachedLock = cachedAsset?.deviceLock
            if (cachedLock != null && !cachedLock.isExpired(now) && cachedLock.uid != uid) {
                return false
            }
            docRef.update("device_lock", lock).awaitOfflineSafe()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to lock asset $assetId", e)
            false
        }
    }

    suspend fun unlockDevice(assetId: String): Boolean {
        if (assetId.isBlank()) return false
        return try {
            assetsRef.document(assetId).update("device_lock", null).awaitOfflineSafe()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to unlock asset $assetId", e)
            false
        }
    }

    suspend fun updatePmDates(assetId: String, lastPmDate: Long, nextPmDue: Long): Boolean {
        if (assetId.isBlank()) return false
        return try {
            assetsRef.document(assetId).update(
                mapOf(
                    "last_pm_date" to lastPmDate,
                    "next_pm_due" to nextPmDue,
                    "status" to "ok",
                    "updated_at" to System.currentTimeMillis()
                )
            ).awaitOfflineSafe()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update PM dates for $assetId", e)
            false
        }
    }

    fun generatePmCode(
        pmsCode: String,
        sequence: Int,
        dateMillis: Long = System.currentTimeMillis()
    ): String = Companion.generatePmCode(pmsCode, sequence, dateMillis)

    fun calculateNextPmDate(baseDate: Long = System.currentTimeMillis()): Long =
        Companion.calculateNextPmDate(baseDate)

    private fun DocumentSnapshot.toAsset(): Asset? {
        return try {
            this.toObject(Asset::class.java)?.apply {
                if (this.id.isEmpty()) this.id = this@toAsset.id
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to deserialize asset ${this.id}", e)
            null
        }
    }

    companion object {
        private const val TAG = "AssetRepository"

        internal fun formatAssetDocId(office: String, seq: Long): String {
            val cleanOffice = office.trim().ifBlank { "ICTO" }.uppercase(Locale.US)
            return "$cleanOffice-${seq.toString().padStart(3, '0')}"
        }

        internal fun formatOfflineAssetDocId(
            office: String,
            seedMillis: Long = System.currentTimeMillis(),
            randomBits: Int = (0..1295).random()
        ): String {
            val cleanOffice = office.trim().ifBlank { "ICTO" }.uppercase(Locale.US)
            val timePart = (seedMillis and 0xFFFFFFL).toString(36).uppercase(Locale.US).padStart(4, '0').takeLast(4)
            val randPart = (randomBits.coerceIn(0, 1295)).toString(36).uppercase(Locale.US).padStart(2, '0')
            return "$cleanOffice-L$timePart$randPart"
        }

        internal fun generatePmCode(
            pmsCode: String,
            sequence: Int,
            dateMillis: Long = System.currentTimeMillis()
        ): String {
            val dateStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(dateMillis))
            val safeCode = pmsCode.ifBlank { "ASSET" }
            return "$safeCode-$dateStr-${sequence.coerceAtLeast(1).toString().padStart(2, '0')}"
        }

        internal fun calculateNextPmDate(baseDate: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = baseDate
            cal.add(Calendar.MONTH, 3)
            return cal.timeInMillis
        }
    }
}
