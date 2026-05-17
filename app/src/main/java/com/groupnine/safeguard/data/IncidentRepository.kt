package com.groupnine.safeguard.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.data.local.IncidentDao
import com.groupnine.safeguard.data.local.IncidentEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID


data class Incident(
    val id: String,
    val seniorUid: String,
    val seniorName: String,
    val triggeredAt: Long,
    val type: String,
    val status: String,
    val location: String? = null,
    val carerUids: List<String> = emptyList()
)

object IncidentTypes {
    const val MANUAL_SOS = "Manual SOS"
    const val FALL_DETECTED = "Fall Detected"
    const val AUDIO_ALERT = "Audio Alert"
}

object IncidentStatus {
    const val ACTIVE = "Active"
    const val RESOLVED = "Resolved"
    const val CANCELLED = "Cancelled"
}


class IncidentRepository(
    private val dao: IncidentDao,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private val uid: String? get() = auth.currentUser?.uid

    fun observeMyIncidents(): Flow<List<Incident>> {
        val currentUid = uid ?: return flowOf(emptyList())
        return dao.observeRelevantIncidents(currentUid).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun refreshFromCloud(): Result<Unit> = runCatching {
        val currentUid = uid ?: throw IllegalStateException("Not signed in")

        // Two simple queries (no orderBy, to avoid composite index requirements).
        // Sorting is done client-side via Room's ORDER BY when observing.
        val myOwnQuery = firestore.collection("incidents")
            .whereEqualTo("seniorUid", currentUid)
            .get()
            .await()

        val asCarerQuery = firestore.collection("incidents")
            .whereArrayContains("carerUids", currentUid)
            .get()
            .await()

        val combined = (myOwnQuery.documents + asCarerQuery.documents)
            .mapNotNull { doc -> doc.data?.let { incidentFromMap(it, doc.id) } }
            .distinctBy { it.id }

        dao.upsertAll(combined.map { it.toEntity() })
    }

    suspend fun recordIncident(
        type: String,
        seniorName: String,
        location: String? = null,
        carerUids: List<String> = emptyList()
    ): Result<Incident> = runCatching {
        val currentUid = uid ?: throw IllegalStateException("Not signed in")

        val incident = Incident(
            id = UUID.randomUUID().toString(),
            seniorUid = currentUid,
            seniorName = seniorName,
            triggeredAt = System.currentTimeMillis(),
            type = type,
            status = IncidentStatus.ACTIVE,
            location = location,
            carerUids = carerUids
        )

        // Write Firestore first — source of truth
        firestore.collection("incidents")
            .document(incident.id)
            .set(incident.toFirestoreMap())
            .await()

        // Mirror to Room
        dao.upsert(incident.toEntity())

        incident
    }

    suspend fun clearCache() = dao.clearAll()
}

// ----- Mapping helpers -----

private fun IncidentEntity.toDomain(): Incident = Incident(
    id = id,
    seniorUid = seniorUid,
    seniorName = seniorName,
    triggeredAt = triggeredAt,
    type = type,
    status = status,
    location = location,
    carerUids = if (carerUidsCsv.isBlank()) emptyList() else carerUidsCsv.split(",")
)

private fun Incident.toEntity(): IncidentEntity = IncidentEntity(
    id = id,
    seniorUid = seniorUid,
    seniorName = seniorName,
    triggeredAt = triggeredAt,
    type = type,
    status = status,
    location = location,
    carerUidsCsv = carerUids.joinToString(",")
)

private fun Incident.toFirestoreMap(): Map<String, Any?> = mapOf(
    "id" to id,
    "seniorUid" to seniorUid,
    "seniorName" to seniorName,
    "triggeredAt" to Timestamp(triggeredAt / 1000, 0),
    "type" to type,
    "status" to status,
    "location" to location,
    "carerUids" to carerUids
)

private fun incidentFromMap(data: Map<String, Any?>, docId: String): Incident? {
    val seniorUid = data["seniorUid"] as? String ?: return null
    val triggeredAtMs = when (val ts = data["triggeredAt"]) {
        is Timestamp -> ts.seconds * 1000
        is Long -> ts
        else -> return null
    }
    @Suppress("UNCHECKED_CAST")
    val carerUids = (data["carerUids"] as? List<String>) ?: emptyList()
    return Incident(
        id = data["id"] as? String ?: docId,
        seniorUid = seniorUid,
        seniorName = data["seniorName"] as? String ?: "Unknown",
        triggeredAt = triggeredAtMs,
        type = data["type"] as? String ?: IncidentTypes.MANUAL_SOS,
        status = data["status"] as? String ?: IncidentStatus.ACTIVE,
        location = data["location"] as? String,
        carerUids = carerUids
    )
}