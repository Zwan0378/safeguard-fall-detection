package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ManageCarersViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()

    private val _carers = MutableStateFlow<List<User>>(emptyList())
    val carers: StateFlow<List<User>> = _carers

    init {
        loadCarers()
    }

    private fun loadCarers() {
        val sessionUser = Session.currentUser.value ?: return
        val sessionCarers = sessionUser.carers

        if (sessionCarers.isNotEmpty()) {
            _carers.value = sessionCarers.toList()
            return
        }

        // Fallback: load from Firestore
        val uid = sessionUser.uid
        viewModelScope.launch {
            try {
                val doc = firestore.collection("users").document(uid).get().await()
                val carerIds = (doc.get("carers") as? List<*> ?: emptyList<Any>())
                    .mapNotNull { entry ->
                        when (entry) {
                            is String -> entry
                            is Map<*, *> -> entry["uid"] as? String
                            else -> null
                        }
                    }
                val loaded = carerIds.mapNotNull { carerId ->
                    try {
                        val carerDoc = firestore.collection("users").document(carerId).get().await()
                        val name = carerDoc.getString("fullName") ?: carerDoc.getString("name") ?: "Unknown"
                        User(uid = carerId, name = name)
                    } catch (_: Exception) { null }
                }
                _carers.value = loaded
            } catch (_: Exception) {}
        }
    }

    fun removeCarer(carerUid: String) {
        val seniorUid = Session.currentUser.value?.uid ?: return

        // Optimistic local update
        _carers.value = _carers.value.filter { it.uid != carerUid }
        Session.currentUser.value?.carers?.removeIf { it.uid == carerUid }

        // Persist to Firestore
        viewModelScope.launch {
            try {
                val doc = firestore.collection("users").document(seniorUid).get().await()
                val current = (doc.get("carers") as? List<*> ?: emptyList<Any>())
                    .filterIsInstance<Map<String, Any?>>()
                    .toMutableList()
                current.removeAll { it["uid"] == carerUid }
                firestore.collection("users").document(seniorUid)
                    .update("carers", current)
                    .await()

                // Also remove this senior from the carer's list
                val carerDoc = firestore.collection("users").document(carerUid).get().await()
                val carerSeniors = (carerDoc.get("seniors") as? List<*> ?: emptyList<Any>())
                    .filterIsInstance<Map<String, Any?>>()
                    .toMutableList()
                carerSeniors.removeAll { it["uid"] == seniorUid }
                firestore.collection("users").document(carerUid)
                    .update("seniors", carerSeniors)
                    .await()
            } catch (_: Exception) {}
        }
    }
}
