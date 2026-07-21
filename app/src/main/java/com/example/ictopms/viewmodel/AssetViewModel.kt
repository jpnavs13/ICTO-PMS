package com.example.ictopms.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ictopms.data.model.Asset
import com.example.ictopms.data.repository.AssetRepository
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
        else assets.filter { it.pmsCode.contains(searchQuery, ignoreCase = true) ||
            it.model.contains(searchQuery, ignoreCase = true) ||
            it.serialNumber.contains(searchQuery, ignoreCase = true) ||
            it.endUser.contains(searchQuery, ignoreCase = true) }
}

class AssetViewModel : ViewModel() {
    private val repository = AssetRepository()
    private val _listState = MutableStateFlow(AssetListUiState())
    val listState: StateFlow<AssetListUiState> = _listState
    private val _detailState = MutableStateFlow<Asset?>(null)
    val detailState: StateFlow<Asset?> = _detailState

    fun loadAssets() {
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true)
            val assets = repository.getAllAssets()
            _listState.value = _listState.value.copy(assets = assets, isLoading = false)
        }
    }

    fun loadAsset(id: String) {
        viewModelScope.launch {
            val asset = repository.getAsset(id)
            _detailState.value = asset
        }
    }

    fun saveAsset(asset: Asset, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true)
            val success = repository.saveAsset(asset)
            if (success) {
                loadAssets()
                onSuccess()
            }
            _listState.value = _listState.value.copy(isLoading = false)
        }
    }

    fun setSearchQuery(query: String) {
        _listState.value = _listState.value.copy(searchQuery = query)
    }

    fun lockDevice(assetId: String, uid: String, name: String) {
        viewModelScope.launch {
            repository.lockDevice(assetId, uid, name)
            loadAsset(assetId)
        }
    }

    fun unlockDevice(assetId: String) {
        viewModelScope.launch {
            repository.unlockDevice(assetId)
            loadAsset(assetId)
        }
    }

    fun deleteAsset(id: String) {
        viewModelScope.launch {
            repository.deleteAsset(id)
            loadAssets()
        }
    }

    fun importAssets(assets: List<Asset>) {
        viewModelScope.launch {
            _listState.value = _listState.value.copy(isLoading = true)
            assets.forEach { repository.saveAsset(it) }
            loadAssets()
            _listState.value = _listState.value.copy(isLoading = false)
        }
    }

    fun clearDetail() {
        _detailState.value = null
    }
}
