package com.groupnine.safeguard.session

import com.groupnine.safeguard.data.ActiveUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Session {
    private val _currentUser = MutableStateFlow<ActiveUser?>(null)
    val currentUser: StateFlow<ActiveUser?> = _currentUser

    fun login(user: ActiveUser) {
        _currentUser.value = user
    }

    fun logout() {
        _currentUser.value = null
    }
}