package com.example.ictopms.util

import android.content.Context
import android.util.Log
import com.example.ictopms.data.repository.PMRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object OfflinePhotoSyncManager {
    private const val TAG = "OfflinePhotoSync"
    private const val PREFS_NAME = "offline_photo_sync_prefs"
    private const val KEY_PENDING_RECORD_IDS = "pending_record_ids"

    private val syncMutex = Mutex()
    private val _pendingCount = MutableStateFlow(0)
    val pendingCount: StateFlow<Int> = _pendingCount

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    fun init(context: Context) {
        _pendingCount.value = loadQueue(context).size
    }

    fun enqueueRecord(context: Context, recordId: String) {
        val trimmed = recordId.trim()
        if (trimmed.isEmpty()) return
        val updated = loadQueue(context) + trimmed
        saveQueue(context, updated)
        _pendingCount.value = updated.size
    }

    suspend fun syncPendingPhotos(context: Context): Int = syncMutex.withLock {
        if (!NetworkMonitor.isOnline(context)) return@withLock 0

        val queue = loadQueue(context)
        if (queue.isEmpty()) {
            _pendingCount.value = 0
            return@withLock 0
        }

        _isSyncing.value = true
        var uploadedPhotosCount = 0
        val remaining = queue.toMutableSet()

        try {
            val pmRepo = PMRepository()
            for (recordId in queue) {
                if (!NetworkMonitor.isOnline(context)) break

                val record = pmRepo.getRecord(recordId)
                if (record == null) {
                    remaining.remove(recordId)
                    continue
                }

                val pendingBefore = record.photos.count { !it.uploaded && it.uri.isNotBlank() }
                if (pendingBefore == 0) {
                    remaining.remove(recordId)
                    continue
                }

                val updatedPhotos = pmRepo.uploadPendingPhotos(record.assetId, record.id, record.photos)
                val pendingAfter = updatedPhotos.count { !it.uploaded && it.uri.isNotBlank() }
                val newlyUploaded = pendingBefore - pendingAfter

                if (newlyUploaded > 0) {
                    uploadedPhotosCount += newlyUploaded
                    pmRepo.saveRecord(record.copy(photos = updatedPhotos))
                }

                if (pendingAfter == 0) {
                    remaining.remove(recordId)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error during offline photo sync", e)
        } finally {
            saveQueue(context, remaining)
            _pendingCount.value = remaining.size
            _isSyncing.value = false
        }

        uploadedPhotosCount
    }

    private fun loadQueue(context: Context): Set<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_RECORD_IDS, "") ?: ""
        return deserializeQueue(raw)
    }

    private fun saveQueue(context: Context, ids: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_RECORD_IDS, serializeQueue(ids))
            .apply()
    }

    internal fun serializeQueue(ids: Set<String>): String =
        ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")

    internal fun deserializeQueue(raw: String): Set<String> =
        raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}
