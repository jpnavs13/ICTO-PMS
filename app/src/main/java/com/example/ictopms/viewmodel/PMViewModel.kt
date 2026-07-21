package com.example.ictopms.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ictopms.data.model.ChecklistTemplate
import com.example.ictopms.data.model.PMPhoto
import com.example.ictopms.data.model.PMRecord
import com.example.ictopms.data.model.PMTask
import com.example.ictopms.data.repository.AssetRepository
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
    private val _state = MutableStateFlow(PMUiState())
    val state: StateFlow<PMUiState> = _state

    fun startNewChecklist(assetId: String, technicianId: String, technicianName: String, designation: String) {
        val tasks = ChecklistTemplate.categories.flatMap { cat ->
            cat.tasks.map { PMTask(category = cat.name, task = it, status = "ok") }
        }
        val record = PMRecord(
            assetId = assetId,
            pmCode = assetRepository.generatePmCode(assetId, 1),
            technicianId = technicianId,
            technicianName = technicianName,
            designation = designation,
            tasks = tasks
        )
        _state.value = PMUiState(record = record, tasks = tasks)
    }

    fun loadExistingChecklist(recordId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val record = repository.getRecord(recordId)
            if (record != null) {
                _state.value = PMUiState(
                    record = record,
                    tasks = record.tasks,
                    findings = record.findings,
                    signature = record.signature,
                    photos = record.photos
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

    fun saveDraft() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true)
            val s = _state.value
            val record = s.record?.copy(
                tasks = s.tasks,
                findings = s.findings,
                signature = s.signature,
                photos = s.photos,
                status = "draft"
            ) ?: return@launch
            repository.saveRecord(record)
            _state.value = _state.value.copy(isSaving = false)
        }
    }

    fun completeChecklist(assetId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true)
            val s = _state.value
            val record = s.record?.copy(
                tasks = s.tasks,
                findings = s.findings,
                signature = s.signature,
                photos = s.photos,
                status = "completed"
            ) ?: return@launch
            val id = repository.saveRecord(record)
            if (id != null) {
                val nextPm = assetRepository.calculateNextPmDate()
                assetRepository.updatePmDates(assetId, System.currentTimeMillis(), nextPm)
            }
            _state.value = _state.value.copy(isSaving = false, record = record.copy(id = id ?: ""))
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
            _state.value = _state.value.copy(isLoading = true)
            val record = repository.getRecord(recordId)
            if (record != null) {
                _state.value = PMUiState(
                    record = record,
                    tasks = record.tasks,
                    findings = record.findings,
                    signature = record.signature,
                    photos = record.photos
                )
            }
            _state.value = _state.value.copy(isLoading = false)
        }
    }

    fun clearState() {
        _state.value = PMUiState()
    }
}
