package com.example.ictopms.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.repository.AssetRepository
import com.example.ictopms.data.repository.AuditRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AssetListUiState(
    val assets: List<Asset> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val searchQuery: String = ""
) {
    val filteredAssets: List<Asset>
        get() = if (searchQuery.isBlank()) assets
        else assets.filter {
            it.pmsCode.contains(searchQuery, ignoreCase = true) ||
                it.model.contains(searchQuery, ignoreCase = true) ||
                it.serialNumber.contains(searchQuery, ignoreCase = true) ||
                it.endUser.contains(searchQuery, ignoreCase = true)
        }

    val overdueCount: Int get() = assets.count { it.computedStatus == "overdue" }
    val dueSoonCount: Int get() = assets.count { it.computedStatus == "due_soon" }
}

class AssetViewModel : ViewModel() {
    private val repository = AssetRepository()
    private val auditRepository = AuditRepository()
    private val _listState = MutableStateFlow(AssetListUiState())
    val listState: StateFlow<AssetListUiState> = _listState
    private val _detailState = MutableStateFlow<Asset?>(null)
    val detailState: StateFlow<Asset?> = _detailState

    fun loadAssets() {
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true, error = null)
            repository.getAllAssetsResult()
                .onSuccess { assets ->
                    _listState.value = _listState.value.copy(assets = assets, isLoading = false)
                }
                .onFailure { e ->
                    _listState.value = _listState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to load assets"
                    )
                }
        }
    }

    fun loadAsset(id: String) {
        viewModelScope.launch {
            val asset = repository.getAsset(id)
            _detailState.value = asset
        }
    }

    fun findAssetByCode(code: String, onResult: (Asset?) -> Unit) {
        viewModelScope.launch {
            val asset = repository.getAssetByAnyCode(code)
            onResult(asset)
        }
    }

    fun saveAsset(
        asset: Asset,
        actingUserId: String = "",
        actingUserName: String = "",
        onSuccess: () -> Unit
    ) {
        val isCreate = asset.id.isBlank()
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true, error = null)
            val saveResult = repository.saveAssetResult(asset)
            saveResult
                .onSuccess { savedId ->
                    auditRepository.log(
                        action = if (isCreate) "create" else "update",
                        entityType = "asset",
                        entityId = savedId,
                        userId = actingUserId,
                        userName = actingUserName
                    )
                    val refreshed = repository.getAllAssetsResult().getOrDefault(_listState.value.assets)
                    _listState.value = _listState.value.copy(assets = refreshed, isLoading = false)
                    onSuccess()
                }
                .onFailure { e ->
                    _listState.value = _listState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to save asset"
                    )
                }
        }
    }

    fun setSearchQuery(query: String) {
        _listState.value = _listState.value.copy(searchQuery = query)
    }

    fun lockDevice(assetId: String, uid: String, name: String) {
        viewModelScope.launch {
            val locked = repository.lockDevice(assetId, uid, name)
            if (!locked) {
                _listState.value = _listState.value.copy(error = "Asset is currently locked by another user")
            }
            loadAsset(assetId)
        }
    }

    fun unlockDevice(
        assetId: String,
        actingUserId: String = "",
        actingUserName: String = "",
        isForceUnlock: Boolean = false
    ) {
        viewModelScope.launch {
            val unlocked = repository.unlockDevice(assetId)
            if (unlocked && isForceUnlock) {
                auditRepository.log(
                    action = "unlock",
                    entityType = "asset",
                    entityId = assetId,
                    userId = actingUserId,
                    userName = actingUserName
                )
            }
            loadAsset(assetId)
        }
    }

    fun deleteAsset(
        id: String,
        actingUserId: String = "",
        actingUserName: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true, error = null)
            val deleted = repository.deleteAsset(id)
            if (deleted) {
                auditRepository.log(
                    action = "delete",
                    entityType = "asset",
                    entityId = id,
                    userId = actingUserId,
                    userName = actingUserName
                )
                val refreshed = repository.getAllAssetsResult().getOrDefault(_listState.value.assets)
                _listState.value = _listState.value.copy(assets = refreshed, isLoading = false)
                onSuccess()
            } else {
                _listState.value = _listState.value.copy(
                    isLoading = false,
                    error = "Failed to delete asset"
                )
            }
        }
    }

    fun importAssets(
        assets: List<Asset>,
        actingUserId: String = "",
        actingUserName: String = "",
        onComplete: (Result<Int>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true, error = null)
            val batchResult = repository.saveAssetsBatch(assets)
            batchResult
                .onSuccess { count ->
                    auditRepository.log(
                        action = "create",
                        entityType = "asset_import",
                        entityId = "batch_$count",
                        userId = actingUserId,
                        userName = actingUserName
                    )
                    val refreshed = repository.getAllAssetsResult().getOrDefault(_listState.value.assets)
                    _listState.value = _listState.value.copy(assets = refreshed, isLoading = false)
                }
                .onFailure { e ->
                    _listState.value = _listState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Import failed"
                    )
                }
            onComplete(batchResult)
        }
    }

    fun clearDetail() {
        _detailState.value = null
    }

    fun clearError() {
        _listState.value = _listState.value.copy(error = null)
    }
}
