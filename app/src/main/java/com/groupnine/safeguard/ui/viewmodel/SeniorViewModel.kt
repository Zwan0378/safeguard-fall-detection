package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
            // Wait for session to be populated before starting listener
            val uid = Session.currentUser.value?.uid
                ?: Session.currentUser.filterNotNull().first().uid
            listenToCarers(uid)
        }
    }

    private fun listenToCarers(uid: String) {
        listenerReg = firestore.collection("users").document(uid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener

                val carerUids = (snapshot.get("carers") as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>()
                    ?.mapNotNull { it["uid"] as? String }
                    ?: emptyList()

                if (carerUids.isEmpty()) {
                    _carers.value = emptyList()
                    _isLoading.value = false
                    return@addSnapshotListener
                }

                // Fetch all carer profiles in parallel for up-to-date names
                viewModelScope.launch {
                    val loaded = carerUids.map { carerId ->
                        async {
                            try {
                                val doc = firestore.collection("users").document(carerId).get().await()
                                val name = doc.getString("fullName") ?: doc.getString("name") ?: "Unknown"
                                User(uid = carerId, name = name)
                            } catch (_: Exception) { null }
                        }
                    }.awaitAll().filterNotNull()
                    _carers.value = loaded
                    Session.currentUser.value?.carers?.clear()
                    Session.currentUser.value?.carers?.addAll(loaded)
                    _isLoading.value = false
                }
            }
    }

    fun pairWithCarer(carerUid: String, onResult: (Boolean) -> Unit) {
        val seniorUid = Session.currentUser.value?.uid ?: return
        val seniorName = Session.currentUser.value?.name ?: return

        viewModelScope.launch {
            try {
                // Fetch carer profile
                val carerDoc = firestore.collection("users").document(carerUid).get().await()
                val carerName = carerDoc.getString("fullName") ?: carerDoc.getString("name") ?: "Unknown"

                // Build SimpleProfile maps
                val seniorEntry = mapOf("uid" to seniorUid, "fullName" to seniorName, "lastIncident" to null)
                val carerEntry = mapOf("uid" to carerUid, "fullName" to carerName, "lastIncident" to null)

                // Update senior's carers list
                val currentCarers = (carerDoc.get("carers") as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>() ?: emptyList()
                if (currentCarers.none { it["uid"] == carerUid }) {
                    // Add carer to senior's carers
                    val seniorDoc = firestore.collection("users").document(seniorUid).get().await()
                    val seniorCarers = ((seniorDoc.get("carers") as? List<*>)
                        ?.filterIsInstance<Map<String, Any?>>() ?: emptyList()).toMutableList()
                    if (seniorCarers.none { it["uid"] == carerUid }) {
                        seniorCarers.add(carerEntry)
                        firestore.collection("users").document(seniorUid)
                            .update("carers", seniorCarers).await()
                    }
                }
                Session.currentUser.value?.carers?.add(User(carerUid, carerName))

                // Add senior to carer's seniors list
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
