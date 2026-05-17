package com.groupnine.safeguard.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.groupnine.safeguard.data.ProfileRepository
import com.groupnine.safeguard.data.auth.UserProfile
import com.groupnine.safeguard.data.local.AppDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false
)

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val repo: ProfileRepository

    val profile: StateFlow<UserProfile?>

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        val dao = AppDatabase.getInstance(application).userProfileDao()
        repo = ProfileRepository(dao)
        profile = repo.observeCurrentProfile().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )
        // Try to pull latest from cloud on creation
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repo.refreshFromCloud().fold(
                onSuccess = { _uiState.update { it.copy(isLoading = false) } },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage
                        )
                    }
                }
            )
        }
    }

    fun saveProfile(fullName: String, phoneNumber: String) {
        if (fullName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Full name cannot be empty") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repo.updateProfile(fullName, phoneNumber).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(isLoading = false, saveSuccess = true)
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = e.localizedMessage ?: "Failed to save"
                        )
                    }
                }
            )
        }
    }

    fun clearCacheOnLogout() {
        viewModelScope.launch {
            repo.clearCache()
        }
    }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }
    fun resetSaveSuccess() = _uiState.update { it.copy(saveSuccess = false) }
}