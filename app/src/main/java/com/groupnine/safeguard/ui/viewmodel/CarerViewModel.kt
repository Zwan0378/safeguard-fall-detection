package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class CarerViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()

    private val _seniors = MutableStateFlow<List<User>>(emptyList())
    val seniors: StateFlow<List<User>> = _seniors

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private var listenerReg: ListenerRegistration? = null

    init {
        viewModelScope.launch {
            val sessionUser = Session.currentUser.value
                ?: Session.currentUser.filterNotNull().first()

            if (sessionUser.seniors.isNotEmpty()) {
                _seniors.value = sessionUser.seniors.toList()
                _isLoading.value = false
            }

            listenToSeniors(sessionUser.uid)
        }
    }

    private fun listenToSeniors(carerUid: String) {
        listenerReg = firestore.collection("users").document(carerUid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener

                val seniors = (snapshot.get("seniors") as? List<*>)?.mapNotNull { entry ->
                    when (entry) {
                        is Map<*, *> -> {
                            val uid = entry["uid"] as? String ?: return@mapNotNull null
                            val name = entry["fullName"] as? String ?: "Unknown"
                            User(uid = uid, name = name)
                        }
                        is String -> User(uid = entry, name = "Unknown") // legacy fallback
                        else -> null
                    }
                } ?: emptyList()

                _seniors.value = seniors
                _isLoading.value = false

                Session.currentUser.value?.seniors?.clear()
                Session.currentUser.value?.seniors?.addAll(seniors)
            }
    }

    fun removeSenior(seniorUid: String) {
        val carerUid = Session.currentUser.value?.uid ?: return

        _seniors.value = _seniors.value.filter { it.uid != seniorUid }
        Session.currentUser.value?.seniors?.removeIf { it.uid == seniorUid }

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
            } catch (_: Exception) { /* UI already reflects the removal */ }
        }
    }

    override fun onCleared() {
        super.onCleared()
        listenerReg?.remove()
    }
}