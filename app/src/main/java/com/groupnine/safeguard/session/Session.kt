package com.groupnine.safeguard.session

import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Session {
    private val _currentUser = MutableStateFlow<ActiveUser?>(null)
    val currentUser: StateFlow<ActiveUser?> = _currentUser

    private val _currentReport = MutableStateFlow<User?>(null)
    val currentReport: StateFlow<User?> = _currentReport

    fun login(user: ActiveUser) {
        _currentUser.value = user
    }

    fun logout() {
        _currentUser.value = null
    }

    fun setReport(user: User) {
        _currentReport.value = user
    }

    fun setReport(uid: String) {
        val user = _currentUser.value?.seniors?.find { it.uid == uid }
        if (user != null) setReport(user)
    }
}