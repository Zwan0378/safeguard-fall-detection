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


class ManageCarersViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()

    private val _carers = MutableStateFlow<List<User>>(emptyList())
    val carers: StateFlow<List<User>> = _carers

    private var listenerReg: ListenerRegistration? = null

    init {
        viewModelScope.launch {
            val sessionUser = Session.currentUser.value
                ?: Session.currentUser.filterNotNull().first()

            if (sessionUser.carers.isNotEmpty()) {
                _carers.value = sessionUser.carers.toList()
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
                Session.currentUser.value?.carers?.clear()
                Session.currentUser.value?.carers?.addAll(carers)
            }
    }

    fun removeCarer(carerUid: String) {
        val seniorUid = Session.currentUser.value?.uid ?: return


        _carers.value = _carers.value.filter { it.uid != carerUid }
        Session.currentUser.value?.carers?.removeIf { it.uid == carerUid }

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

                val carerDoc = firestore.collection("users").document(carerUid).get().await()
                val carerSeniors = (carerDoc.get("seniors") as? List<*> ?: emptyList<Any>())
                    .filterIsInstance<Map<String, Any?>>()
                    .toMutableList()
                carerSeniors.removeAll { it["uid"] == seniorUid }
                firestore.collection("users").document(carerUid)
                    .update("seniors", carerSeniors)
                    .await()
            } catch (_: Exception) { /* UI already reflects the removal */ }
        }
    }

    override fun onCleared() {
        super.onCleared()
        listenerReg?.remove()
    }
}