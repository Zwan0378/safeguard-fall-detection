package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.auth.AuthRepository
import com.groupnine.safeguard.data.auth.AuthResult
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isAuthSuccess: Boolean = false,
    val resetEmailSent: Boolean = false
)

class AuthViewModel(
    private val repo: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val isLoggedIn: Boolean get() = repo.isLoggedIn

    fun login(email: String, password: String) {
        if (!validateLoginInput(email, password)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.signIn(email, password)) {
                is AuthResult.Success -> {
                    Session.login(ActiveUser(name = result.data.fullName))
                    _uiState.update { it.copy(isLoading = false, isAuthSuccess = true) }
                }
                is AuthResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun signUp(fullName: String, email: String, password: String, confirmPassword: String) {
        if (!validateSignUpInput(fullName, email, password, confirmPassword)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.signUp(fullName, email, password)) {
                is AuthResult.Success -> {
                    Session.login(ActiveUser(name = result.data.fullName))
                    _uiState.update { it.copy(isLoading = false, isAuthSuccess = true) }
                }
                is AuthResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank() || !email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid email") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repo.sendPasswordReset(email)) {
                is AuthResult.Success -> _uiState.update {
                    it.copy(isLoading = false, resetEmailSent = true)
                }
                is AuthResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun signOut() {
        repo.signOut()
        Session.logout()
        _uiState.value = AuthUiState()
    }

    fun clearError() = _uiState.update { it.copy(errorMessage = null) }
    fun resetState() { _uiState.value = AuthUiState() }

    private fun validateLoginInput(email: String, password: String): Boolean {
        val msg = when {
            email.isBlank() -> "Please enter your email"
            !email.contains("@") -> "Invalid email format"
            password.isBlank() -> "Please enter your password"
            else -> null
        }
        if (msg != null) {
            _uiState.update { it.copy(errorMessage = msg) }
            return false
        }
        return true
    }

    private fun validateSignUpInput(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        val msg = when {
            fullName.isBlank() -> "Please enter your full name"
            email.isBlank() || !email.contains("@") -> "Invalid email"
            password.length < 8 -> "Password must be at least 8 characters"
            !password.any { it.isUpperCase() } -> "Password must contain at least one uppercase letter"
            !password.any { !it.isLetterOrDigit() } -> "Password must contain at least one symbol (e.g. !@#?)"
            confirmPassword != password -> "Passwords do not match"
            else -> null
        }
        if (msg != null) {
            _uiState.update { it.copy(errorMessage = msg) }
            return false
        }
        return true
    }
}