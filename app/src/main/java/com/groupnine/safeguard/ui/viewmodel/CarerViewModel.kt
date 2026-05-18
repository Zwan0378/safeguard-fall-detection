package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.groupnine.safeguard.data.Status
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.data.auth.AuthRepository
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class CarerViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()
    private val authRepository = AuthRepository()

    private val _seniors = MutableStateFlow<List<User>>(emptyList())
    val seniors: StateFlow<List<User>> = _seniors

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private var listenerReg: ListenerRegistration? = null

    init {
        viewModelScope.launch {
            val uid = Session.currentUser.value?.uid
                ?: Session.currentUser.filterNotNull().first().uid
            loadSeniors(uid)
        }
    }

    private fun loadSeniors(carerUid: String) {
        listenerReg = firestore.collection("users").document(carerUid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener

                val seniorIds = (snapshot.get("seniors") as? List<*> ?: emptyList<Any>())
                    .mapNotNull { entry ->
                        when (entry) {
                            is String -> entry
                            is Map<*, *> -> entry["uid"] as? String
                            else -> null
                        }
                    }

                if (seniorIds.isEmpty()) {
                    _seniors.value = emptyList()
                    _isLoading.value = false
                    return@addSnapshotListener
                }

                viewModelScope.launch {
                    val loaded = seniorIds.mapNotNull { uid ->
                        try {
                            val doc = firestore.collection("users").document(uid).get().await()
                            val name = doc.getString("fullName") ?: doc.getString("name") ?: "Unknown"
                            val statusStr = doc.getString("status") ?: "SAFE"
                            val status = runCatching { Status.valueOf(statusStr) }.getOrDefault(Status.SAFE)
                            User(uid = uid, name = name, status = status)
                        } catch (_: Exception) {
                            null
                        }
                    }
                    _seniors.value = loaded
                    Session.currentUser.value?.seniors?.clear()
                    Session.currentUser.value?.seniors?.addAll(loaded)
                    _isLoading.value = false
                }
            }
    }

    fun removeSenior(seniorUid: String) {
        val carerUid = Session.currentUser.value?.uid ?: return
        viewModelScope.launch {
            try {
                val doc = firestore.collection("users").document(carerUid).get().await()
                val current = (doc.get("seniors") as? List<*> ?: emptyList<Any>())
                    .filterIsInstance<Map<String, Any?>>()
                    .toMutableList()
                current.removeAll { it["uid"] == seniorUid }
                firestore.collection("users").document(carerUid)
                    .update("seniors", current)
                    .await()
            } catch (_: Exception) {}
        }
    }

    override fun onCleared() {
        super.onCleared()
        listenerReg?.remove()
    }
}
