package com.groupnine.safeguard.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date

class CarerPairingViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()

    fun pairWithSenior(code: String, onResult: (Boolean, String) -> Unit) {
        val carerUid = Session.currentUser.value?.uid ?: return onResult(false, "Not logged in")
        val carerName = Session.currentUser.value?.name ?: return onResult(false, "Not logged in")

        viewModelScope.launch {
            try {
                // 1. Look up the pairing code
                val codeDoc = firestore.collection("pairing_codes")
                    .document(code.uppercase()).get().await()

                if (!codeDoc.exists()) {
                    onResult(false, "Code not found. Check and try again.")
                    return@launch
                }

                // 2. Check expiry
                val expiresAt = codeDoc.get("expiresAt") as? Timestamp
                if (expiresAt != null && expiresAt.toDate().before(Date())) {
                    firestore.collection("pairing_codes").document(code.uppercase()).delete()
                    onResult(false, "Code expired. Ask the senior to generate a new one.")
                    return@launch
                }

                val seniorUid = codeDoc.getString("seniorUid") ?: run {
                    onResult(false, "Invalid code data."); return@launch
                }
                val seniorName = codeDoc.getString("seniorName") ?: "Unknown"

                // Prevent self-pairing
                if (seniorUid == carerUid) {
                    onResult(false, "You cannot pair with yourself.")
                    return@launch
                }

                val carerEntry = mapOf("uid" to carerUid, "fullName" to carerName, "lastIncident" to null)
                val seniorEntry = mapOf("uid" to seniorUid, "fullName" to seniorName, "lastIncident" to null)

                // 3. Add carer to senior's carers list
                val seniorDoc = firestore.collection("users").document(seniorUid).get().await()
                val seniorCarers = ((seniorDoc.get("carers") as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>() ?: emptyList()).toMutableList()
                if (seniorCarers.none { it["uid"] == carerUid }) {
                    seniorCarers.add(carerEntry)
                    firestore.collection("users").document(seniorUid)
                        .update("carers", seniorCarers).await()
                }

                // 4. Add senior to carer's seniors list
                val carerDoc = firestore.collection("users").document(carerUid).get().await()
                val carerSeniors = ((carerDoc.get("seniors") as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>() ?: emptyList()).toMutableList()
                if (carerSeniors.none { it["uid"] == seniorUid }) {
                    carerSeniors.add(seniorEntry)
                    firestore.collection("users").document(carerUid)
                        .update("seniors", carerSeniors).await()
                }
                Session.currentUser.value?.seniors?.add(User(seniorUid, seniorName))

                // 5. Delete used pairing code
                firestore.collection("pairing_codes").document(code.uppercase()).delete()

                onResult(true, "✅ Paired with ${seniorName}!")

            } catch (e: Exception) {
                onResult(false, "Something went wrong. Please try again.")
            }
        }
    }
}
