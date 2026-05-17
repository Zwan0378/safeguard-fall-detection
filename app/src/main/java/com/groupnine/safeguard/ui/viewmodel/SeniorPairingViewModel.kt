package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date

class SeniorPairingViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()

    private val _pairingCode = MutableStateFlow<String?>(null)
    val pairingCode: StateFlow<String?> = _pairingCode

    private val _isGenerating = MutableStateFlow(true)
    val isGenerating: StateFlow<Boolean> = _isGenerating

    init {
        generateCode()
    }

    private fun generateCode() {
        val uid = Session.currentUser.value?.uid ?: return
        val name = Session.currentUser.value?.name ?: "Unknown"

        viewModelScope.launch {
            _isGenerating.value = true
            try {
                // Try up to 5 times to get a unique code
                repeat(5) {
                    val candidate = buildCode()
                    val doc = firestore.collection("pairing_codes")
                        .document(candidate).get().await()

                    if (!doc.exists()) {
                        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 10 * 60 * 1000))
                        firestore.collection("pairing_codes").document(candidate).set(
                            mapOf(
                                "seniorUid"  to uid,
                                "seniorName" to name,
                                "createdAt"  to Timestamp.now(),
                                "expiresAt"  to expiresAt
                            )
                        ).await()
                        _pairingCode.value = candidate
                        _isGenerating.value = false
                        return@launch
                    }
                }
            } catch (_: Exception) {}
            _isGenerating.value = false
        }
    }

    fun refresh() { generateCode() }

    // Format: AB-123-456  (matches scanner pattern ^[A-Z]{2}-\d{3}-\d{3}$)
    private fun buildCode(): String {
        val letters = (1..2).map { ('A'..'Z').random() }.joinToString("")
        val n1 = (100..999).random()
        val n2 = (100..999).random()
        return "$letters-$n1-$n2"
    }

    override fun onCleared() {
        super.onCleared()
        // Clean up unused code from Firestore when user leaves screen
        val code = _pairingCode.value ?: return
        firestore.collection("pairing_codes").document(code).delete()
    }
}
