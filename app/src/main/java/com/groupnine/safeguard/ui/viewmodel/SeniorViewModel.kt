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

class SeniorViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()

    private val _carers = MutableStateFlow<List<User>>(emptyList())
    val carers: StateFlow<List<User>> = _carers

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private var listenerReg: ListenerRegistration? = null

    init {
        viewModelScope.launch {
            val sessionUser = Session.currentUser.value
                ?: Session.currentUser.filterNotNull().first()

            // Instant first render from Session (avoids loading spinner on re-entry).
            if (sessionUser.carers.isNotEmpty()) {
                _carers.value = sessionUser.carers.toList()
                _isLoading.value = false
            }

            listenToCarers(sessionUser.uid)
        }
    }

    private fun listenToCarers(seniorUid: String) {
        listenerReg = firestore.collection("users").document(seniorUid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener

                val carers = (snapshot.get("carers") as? List<*>)?.mapNotNull { entry ->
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

                _carers.value = carers
                _isLoading.value = false

                Session.currentUser.value?.carers?.clear()
                Session.currentUser.value?.carers?.addAll(carers)
            }
    }

    fun setAlertStatus(alert: Boolean) {
        val uid = Session.currentUser.value?.uid ?: return
        viewModelScope.launch {
            try {
                firestore.collection("users").document(uid)
                    .update("status", if (alert) "ALERT" else "SAFE")
                    .await()
            } catch (_: Exception) { /* best effort */ }
        }
    }

    fun pairWithCarer(carerUid: String, onResult: (Boolean) -> Unit) {
        val seniorUid = Session.currentUser.value?.uid ?: return
        val seniorName = Session.currentUser.value?.name ?: return

        viewModelScope.launch {
            try {
                val carerDoc = firestore.collection("users").document(carerUid).get().await()
                val carerName = carerDoc.getString("fullName") ?: carerDoc.getString("name") ?: "Unknown"

                val seniorEntry = mapOf("uid" to seniorUid, "fullName" to seniorName, "lastIncident" to null)
                val carerEntry = mapOf("uid" to carerUid, "fullName" to carerName, "lastIncident" to null)

                val seniorDoc = firestore.collection("users").document(seniorUid).get().await()
                val seniorCarers = ((seniorDoc.get("carers") as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>() ?: emptyList()).toMutableList()
                if (seniorCarers.none { it["uid"] == carerUid }) {
                    seniorCarers.add(carerEntry)
                    firestore.collection("users").document(seniorUid)
                        .update("carers", seniorCarers).await()
                }
                Session.currentUser.value?.carers?.add(User(carerUid, carerName))

                val carerSeniors = ((carerDoc.get("seniors") as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>() ?: emptyList()).toMutableList()
                if (carerSeniors.none { it["uid"] == seniorUid }) {
                    carerSeniors.add(seniorEntry)
                    firestore.collection("users").document(carerUid)
                        .update("seniors", carerSeniors).await()
                }

                onResult(true)
            } catch (_: Exception) {
                onResult(false)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        listenerReg?.remove()
    }
}