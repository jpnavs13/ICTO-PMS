package com.example.ictopms.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ictopms.data.model.ChecklistTemplate
import com.example.ictopms.data.model.PMPhoto
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.data.model.PMTask
import com.example.ictopms.data.repository.AssetRepository
import com.example.ictopms.data.repository.AuditRepository
import com.example.ictopms.data.repository.PMRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PMUiState(
    val record: PMRecord? = null,
    val tasks: List<PMTask> = emptyList(),
    val findings: String = "",
    val signature: String = "",
    val photos: List<PMPhoto> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val history: List<PMRecord> = emptyList()
)

class PMViewModel : ViewModel() {
    private val repository = PMRepository()
    private val assetRepository = AssetRepository()
    private val auditRepository = AuditRepository()
    private val _state = MutableStateFlow(PMUiState())
    val state: StateFlow<PMUiState> = _state

    fun startNewChecklist(
        assetId: String,
        pmsCode: String,
        technicianId: String,
        technicianName: String,
        designation: String
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val existingDraft = repository.getDraftRecord(assetId, technicianId)

            if (existingDraft != null) {
                _state.value = _state.value.copy(
                    record = existingDraft,
                    tasks = existingDraft.tasks,
                    findings = existingDraft.findings,
                    signature = existingDraft.signature,
                    photos = existingDraft.photos,
                    isLoading = false
                )
            } else {
                val now = System.currentTimeMillis()
                val existingHistory = repository.getRecordsForAsset(assetId)
                val todaySeq = PMRepository.countRecordsOnSameDay(existingHistory, now) + 1
                val tasks = ChecklistTemplate.categories.flatMap { cat ->
                    cat.tasks.map { PMTask(category = cat.name, task = it, status = "ok") }
                }
                val record = PMRecord(
                    assetId = assetId,
                    pmCode = assetRepository.generatePmCode(pmsCode, todaySeq, now),
                    technicianId = technicianId,
                    technicianName = technicianName,
                    designation = designation,
                    date = now,
                    tasks = tasks
                )
                _state.value = _state.value.copy(
                    record = record,
                    tasks = tasks,
                    findings = "",
                    signature = "",
                    photos = emptyList(),
                    isLoading = false,
                    history = existingHistory
                )
            }
        }
    }

    fun loadExistingChecklist(recordId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val record = repository.getRecord(recordId)
            if (record != null) {
                _state.value = _state.value.copy(
                    record = record,
                    tasks = record.tasks,
                    findings = record.findings,
                    signature = record.signature,
                    photos = record.photos,
                    isLoading = false
                )
            } else {
                _state.value = _state.value.copy(isLoading = false, error = "Record not found")
            }
        }
    }

    fun updateTaskStatus(index: Int, status: String) {
        val updatedTasks = _state.value.tasks.toMutableList()
        if (index in updatedTasks.indices) {
            updatedTasks[index] = updatedTasks[index].copy(status = status)
            _state.value = _state.value.copy(tasks = updatedTasks)
        }
    }

    fun updateFindings(text: String) {
        _state.value = _state.value.copy(findings = text)
    }

    fun updateSignature(sig: String) {
        _state.value = _state.value.copy(signature = sig)
    }

    fun addPhoto(photo: PMPhoto) {
        _state.value = _state.value.copy(photos = _state.value.photos + photo)
    }

    fun removePhoto(index: Int) {
        val updated = _state.value.photos.toMutableList()
        if (index in updated.indices) {
            updated.removeAt(index)
            _state.value = _state.value.copy(photos = updated)
        }
    }

    fun saveDraft(onPendingPhotosQueued: (String) -> Unit = {}) {
        val s = _state.value
        val baseRecord = s.record ?: run {
            _state.value = s.copy(error = "No active checklist to save")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            val targetId = baseRecord.id.ifBlank { repository.allocateRecordId() }
            val uploadedPhotos = repository.uploadPendingPhotos(baseRecord.assetId, targetId, s.photos)
            val recordToSave = baseRecord.copy(
                id = targetId,
                tasks = s.tasks,
                findings = s.findings,
                signature = s.signature,
                photos = uploadedPhotos,
                status = "draft"
            )

            val savedId = repository.saveRecord(recordToSave)
            if (savedId != null) {
                if (uploadedPhotos.any { !it.uploaded && it.uri.isNotBlank() }) {
                    onPendingPhotosQueued(savedId)
                }
                _state.value = _state.value.copy(
                    record = recordToSave.copy(id = savedId),
                    photos = uploadedPhotos,
                    isSaving = false
                )
            } else {
                _state.value = _state.value.copy(isSaving = false, error = "Failed to save draft")
            }
        }
    }

    fun completeChecklist(
        assetId: String,
        onPendingPhotosQueued: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val s = _state.value
        val baseRecord = s.record ?: run {
            _state.value = s.copy(error = "No active checklist to complete")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            val targetId = baseRecord.id.ifBlank { repository.allocateRecordId() }
            val uploadedPhotos = repository.uploadPendingPhotos(assetId, targetId, s.photos)
            val record = baseRecord.copy(
                id = targetId,
                tasks = s.tasks,
                findings = s.findings,
                signature = s.signature,
                photos = uploadedPhotos,
                status = "completed"
            )
            val savedId = repository.saveRecord(record)
            if (savedId != null) {
                if (uploadedPhotos.any { !it.uploaded && it.uri.isNotBlank() }) {
                    onPendingPhotosQueued(savedId)
                }
                val lastPm = record.date
                val nextPm = assetRepository.calculateNextPmDate(lastPm)
                assetRepository.updatePmDates(assetId, lastPm, nextPm)
                assetRepository.unlockDevice(assetId)
                auditRepository.log(
                    action = "complete",
                    entityType = "pm_record",
                    entityId = savedId,
                    userId = record.technicianId,
                    userName = record.technicianName
                )
                val updatedHistory = repository.getRecordsForAsset(assetId)
                _state.value = _state.value.copy(
                    isSaving = false,
                    record = record.copy(id = savedId),
                    photos = uploadedPhotos,
                    history = updatedHistory
                )
                onSuccess()
            } else {
                _state.value = _state.value.copy(
                    isSaving = false,
                    error = "Failed to complete inspection. Please try again."
                )
            }
        }
    }

    fun loadHistory(assetId: String) {
        viewModelScope.launch {
            val records = repository.getRecordsForAsset(assetId)
            _state.value = _state.value.copy(history = records)
        }
    }

    fun loadRecordDetail(recordId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val record = repository.getRecord(recordId)
            if (record != null) {
                _state.value = _state.value.copy(
                    record = record,
                    tasks = record.tasks,
                    findings = record.findings,
                    signature = record.signature,
                    photos = record.photos,
                    isLoading = false
                )
            } else {
                _state.value = _state.value.copy(isLoading = false, error = "Record not found")
            }
        }
    }

    suspend fun fetchCompletedRecords(): List<PMRecord> = repository.getAllCompletedRecords()

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
