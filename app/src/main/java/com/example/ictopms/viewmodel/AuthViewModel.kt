package com.example.ictopms.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ictopms.data.model.User
import com.example.ictopms.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isInitializing: Boolean = true,
    val isLoggedIn: Boolean = false,
    val currentUser: User? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val technicians: List<User> = emptyList()
)

class AuthViewModel : ViewModel() {
    private val repository = AuthRepository()
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState

    init {
        restoreSession()
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val uid = repository.getCurrentUid()
            if (uid == null) {
                _uiState.value = _uiState.value.copy(isInitializing = false, isLoggedIn = false)
                return@launch
            }

            val user = repository.getCurrentUser()
            if (user != null && user.role.isNotBlank()) {
                _uiState.value = _uiState.value.copy(
                    isInitializing = false,
                    isLoggedIn = true,
                    currentUser = user
                )
            } else {
                repository.signOut()
                _uiState.value = _uiState.value.copy(isInitializing = false, isLoggedIn = false)
            }
        }
    }

    fun login(email: String, pin: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.loginWithPin(email, pin)
            if (result.success) {
                _uiState.value = _uiState.value.copy(
                    isInitializing = false,
                    isLoggedIn = true,
                    currentUser = result.user,
                    isLoading = false
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.error
                )
            }
        }
    }

    fun createUser(user: User, pin: String) {
        val current = _uiState.value.currentUser
        if (current?.role != "admin") {
            _uiState.value = _uiState.value.copy(error = "Only administrators can add technicians")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.createUser(user.copy(createdBy = current.uid), pin)
            if (result.success) {
                val techs = repository.getAllTechnicians()
                _uiState.value = _uiState.value.copy(
                    technicians = techs,
                    isLoading = false
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.error
                )
            }
        }
    }

    fun removeTechnician(uid: String) {
        if (_uiState.value.currentUser?.role != "admin") {
            _uiState.value = _uiState.value.copy(error = "Only administrators can remove technicians")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.removeTechnician(uid)
            if (result.success) {
                val techs = repository.getAllTechnicians()
                _uiState.value = _uiState.value.copy(technicians = techs, isLoading = false)
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false, error = result.error)
            }
        }
    }

    fun changePin(currentPin: String, newPin: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.changePin(currentPin, newPin)
            _uiState.value = _uiState.value.copy(isLoading = false)
            onResult(result.success, result.error)
        }
    }

    fun loadTechnicians() {
        viewModelScope.launch {
            val techs = repository.getAllTechnicians()
            _uiState.value = _uiState.value.copy(technicians = techs)
        }
    }

    fun logout() {
        repository.signOut()
        _uiState.value = AuthUiState(isInitializing = false)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
