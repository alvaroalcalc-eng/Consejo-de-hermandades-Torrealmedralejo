package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ConsejoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Gmail para realizar esta acción.")

    private fun requireVerifiedEmail(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Debes iniciar sesión con Gmail para realizar esta acción.")
        val email = user.email?.trim()?.lowercase(Locale.ROOT)
        require(!email.isNullOrBlank()) { "La cuenta no dispone de un correo electrónico válido." }
        return email
    }

    private fun unwrapAndLogStreamError(
        error: Throwable,
        operation: OperationType,
        path: String,
        expectedUid: String? = null
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val exceptionToLog = fsError ?: (error as? Exception)
        if (exceptionToLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
    }

    // --- PUBLIC STREAMS (Zero PII) ---

    fun observePublicEvents(): Flow<List<PublicEvent>> =
        db.collection("public_events")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PublicEvent::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareBy({ it.eventDate }, { it.eventTime.ifBlank { "23:59" } }))
            }
            .catch { error ->
                unwrapAndLogStreamError(error, OperationType.LIST, "public_events")
                throw error
            }

    fun observeHermandades(): Flow<List<Hermandad>> =
        db.collection("hermandades")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Hermandad::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.name.lowercase(Locale.ROOT) }
            }
            .catch { error ->
                unwrapAndLogStreamError(error, OperationType.LIST, "hermandades")
                throw error
            }

    fun observeAnnouncements(): Flow<List<Announcement>> =
        db.collection("announcements")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Announcement::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLogStreamError(error, OperationType.LIST, "announcements")
                throw error
            }

    // --- AUTHENTICATED ROLE CHECK ---

    suspend fun checkIsCouncilMember(rawEmail: String?): Boolean {
        val email = rawEmail?.trim()?.lowercase(Locale.ROOT) ?: return false
        if (email == PRIMARY_ADMIN_EMAIL) return true
        if (auth.currentUser == null) return false
        val docId = emailToDocId(email)
        return try {
            val doc = db.collection("council_members").document(docId).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "council_members/$docId")
            false
        }
    }

    // --- AUTHENTICATED REQUEST STREAMS ---

    fun observeMyRequests(uid: String): Flow<List<EventRequest>> = flow {
        require(uid.isNotBlank()) { "UID requerido para consultar solicitudes." }
        emitAll(
            db.collection("event_requests")
                .whereEqualTo("requesterId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EventRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, "event_requests", uid)
                    throw error
                }
        )
    }

    fun observeAllRequests(councilUid: String): Flow<List<EventRequest>> = flow {
        require(councilUid.isNotBlank()) { "UID de miembro requerido." }
        emitAll(
            db.collection("event_requests")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        EventRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<EventRequest> {
                            when (it.statusEnum) {
                                RequestStatus.PENDIENTE -> 0
                                RequestStatus.ACEPTADO -> 1
                                RequestStatus.RECHAZADO -> 2
                            }
                        }.thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, "event_requests", councilUid)
                    throw error
                }
        )
    }

    fun observeCouncilMembers(councilUid: String): Flow<List<CouncilMember>> = flow {
        require(councilUid.isNotBlank()) { "UID de miembro requerido." }
        emitAll(
            db.collection("council_members")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CouncilMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.email.lowercase(Locale.ROOT) }
                }
                .catch { error ->
                    unwrapAndLogStreamError(error, OperationType.LIST, "council_members", councilUid)
                    throw error
                }
        )
    }

    // --- HERMANO MAYOR MUTATIONS ---

    suspend fun submitEventRequest(
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String
    ): Result<Unit> {
        var docPath = "event_requests"
        return try {
            val uid = requireUid()
            val email = requireVerifiedEmail()
            val displayName = auth.currentUser?.displayName?.trim()
                ?.takeIf { it.isNotBlank() }?.take(120)
                ?: email.substringBefore("@").take(120)

            val cleanHermandad = hermandad.trim()
            val cleanTitle = title.trim()
            val cleanDate = eventDate.trim()
            val cleanDesc = description.trim()
            val cleanTime = eventTime.trim().take(10)
            val cleanLocation = location.trim().take(120)

            require(cleanHermandad.length in 2..100) { "La hermandad debe tener entre 2 y 100 caracteres." }
            require(cleanTitle.length in 2..120) { "El título debe tener entre 2 y 120 caracteres." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) { "Selecciona una fecha válida." }
            require(cleanDesc.length in 5..1500) { "La descripción debe tener entre 5 y 1500 caracteres." }

            val docRef = db.collection("event_requests").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "requesterId" to uid,
                "requesterEmail" to email,
                "requesterName" to displayName,
                "hermandad" to cleanHermandad,
                "title" to cleanTitle,
                "eventDate" to cleanDate,
                "category" to category.name,
                "description" to cleanDesc,
                "status" to RequestStatus.PENDIENTE.name,
                "wasModifiedByCouncil" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanTime.isNotBlank()) payload["eventTime"] = cleanTime
            if (cleanLocation.isNotBlank()) payload["location"] = cleanLocation

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOwnPendingRequest(
        requestId: String,
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String
    ): Result<Unit> {
        val docPath = "event_requests/$requestId"
        return try {
            requireUid()
            require(requestId.isNotBlank()) { "Solicitud no válida." }
            val cleanHermandad = hermandad.trim()
            val cleanTitle = title.trim()
            val cleanDate = eventDate.trim()
            val cleanDesc = description.trim()
            require(cleanHermandad.length in 2..100) { "La hermandad debe tener entre 2 y 100 caracteres." }
            require(cleanTitle.length in 2..120) { "El título debe tener entre 2 y 120 caracteres." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) { "Fecha no válida." }
            require(cleanDesc.length in 5..1500) { "La descripción debe tener entre 5 y 1500 caracteres." }

            val updates = mutableMapOf<String, Any>(
                "hermandad" to cleanHermandad,
                "title" to cleanTitle,
                "eventDate" to cleanDate,
                "category" to category.name,
                "description" to cleanDesc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (eventTime.trim().isNotBlank()) updates["eventTime"] = eventTime.trim().take(10)
            if (location.trim().isNotBlank()) updates["location"] = location.trim().take(120)

            db.collection("event_requests").document(requestId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRequest(requestId: String): Result<Unit> {
        val docPath = "event_requests/$requestId"
        return try {
            requireUid()
            require(requestId.isNotBlank()) { "Solicitud no válida." }
            db.collection("event_requests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- COUNCIL MEMBER MANAGEMENT MUTATIONS ---

    suspend fun acceptAndPublishRequest(
        request: EventRequest,
        editedHermandad: String = request.hermandad,
        editedTitle: String = request.title,
        editedDate: String = request.eventDate,
        editedTime: String = request.eventTime,
        editedCategory: EventCategory = request.categoryEnum,
        editedLocation: String = request.location,
        editedDescription: String = request.description,
        councilNotes: String = "",
        markAsModified: Boolean = false
    ): Result<Unit> {
        val reqPath = "event_requests/${request.id}"
        return try {
            requireUid()
            require(request.id.isNotBlank()) { "ID de solicitud no válido." }

            val cleanHermandad = editedHermandad.trim()
            val cleanTitle = editedTitle.trim()
            val cleanDate = editedDate.trim()
            val cleanTime = editedTime.trim().take(10)
            val cleanLocation = editedLocation.trim().take(120)
            val cleanDescription = editedDescription.trim()
            val cleanNotes = councilNotes.trim().take(600)

            require(cleanHermandad.length in 2..100) { "La hermandad debe tener entre 2 y 100 caracteres." }
            require(cleanTitle.length in 2..120) { "El título debe tener entre 2 y 120 caracteres." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) { "Fecha no válida." }
            require(cleanDescription.length in 5..1500) { "La descripción debe tener entre 5 y 1500 caracteres." }

            val batch = db.batch()
            val reqRef = db.collection("event_requests").document(request.id)
            val eventRef = if (request.publishedEventId.isNotBlank()) {
                db.collection("public_events").document(request.publishedEventId)
            } else {
                db.collection("public_events").document()
            }

            val eventPayload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "hermandad" to cleanHermandad,
                "eventDate" to cleanDate,
                "category" to editedCategory.name,
                "description" to cleanDescription,
                "sourceRequestId" to request.id,
                "status" to EventStatus.PUBLICADO.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanTime.isNotBlank()) eventPayload["eventTime"] = cleanTime
            if (cleanLocation.isNotBlank()) eventPayload["location"] = cleanLocation
            if (cleanNotes.isNotBlank()) eventPayload["councilNote"] = cleanNotes

            if (request.publishedEventId.isBlank()) {
                eventPayload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(eventRef, eventPayload)
            } else {
                batch.update(eventRef, eventPayload)
            }

            val requestUpdates = mutableMapOf<String, Any>(
                "hermandad" to cleanHermandad,
                "title" to cleanTitle,
                "eventDate" to cleanDate,
                "category" to editedCategory.name,
                "description" to cleanDescription,
                "status" to RequestStatus.ACEPTADO.name,
                "publishedEventId" to eventRef.id,
                "wasModifiedByCouncil" to (markAsModified || request.wasModifiedByCouncil),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanTime.isNotBlank()) requestUpdates["eventTime"] = cleanTime
            if (cleanLocation.isNotBlank()) requestUpdates["location"] = cleanLocation
            if (cleanNotes.isNotBlank()) requestUpdates["councilNotes"] = cleanNotes

            batch.update(reqRef, requestUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun rejectRequest(requestId: String, reason: String): Result<Unit> {
        val docPath = "event_requests/$requestId"
        return try {
            requireUid()
            require(requestId.isNotBlank()) { "Solicitud no válida." }
            val cleanReason = reason.trim().take(600)
                .ifBlank { "Tu solicitud no ha podido ser aprobada para la fecha indicada." }
            db.collection("event_requests").document(requestId).update(
                mapOf(
                    "status" to RequestStatus.RECHAZADO.name,
                    "rejectionReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun savePublicEvent(
        existingId: String?,
        title: String,
        hermandad: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        councilNote: String,
        status: EventStatus = EventStatus.PUBLICADO
    ): Result<Unit> {
        val isEdit = !existingId.isNullOrBlank()
        var docPath = if (isEdit) "public_events/$existingId" else "public_events"
        return try {
            requireUid()
            val cleanTitle = title.trim()
            val cleanHermandad = hermandad.trim()
            val cleanDate = eventDate.trim()
            val cleanDesc = description.trim()
            val cleanTime = eventTime.trim().take(10)
            val cleanLocation = location.trim().take(120)
            val cleanNote = councilNote.trim().take(600)

            require(cleanTitle.length in 2..120) { "El título debe tener entre 2 y 120 caracteres." }
            require(cleanHermandad.length in 2..100) { "La hermandad debe tener entre 2 y 100 caracteres." }
            require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) { "Fecha no válida." }
            require(cleanDesc.length in 1..1500) { "La descripción no puede estar vacía." }

            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "hermandad" to cleanHermandad,
                "eventDate" to cleanDate,
                "category" to category.name,
                "description" to cleanDesc,
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanTime.isNotBlank()) payload["eventTime"] = cleanTime
            if (cleanLocation.isNotBlank()) payload["location"] = cleanLocation
            if (cleanNote.isNotBlank()) payload["councilNote"] = cleanNote

            if (isEdit) {
                db.collection("public_events").document(existingId).update(payload).await()
            } else {
                val ref = db.collection("public_events").document()
                docPath = ref.path
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePublicEvent(eventId: String): Result<Unit> {
        val docPath = "public_events/$eventId"
        return try {
            requireUid()
            require(eventId.isNotBlank()) { "Evento no válido." }
            db.collection("public_events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveHermandad(
        existingId: String?,
        name: String,
        titular: String,
        sede: String,
        colorHex: String,
        hermanoMayorNombre: String,
        descripcion: String
    ): Result<Unit> {
        val isEdit = !existingId.isNullOrBlank()
        var docPath = if (isEdit) "hermandades/$existingId" else "hermandades"
        return try {
            requireUid()
            val cleanName = name.trim()
            val cleanTitular = titular.trim()
            val cleanSede = sede.trim()
            val cleanHex = colorHex.trim().uppercase(Locale.ROOT)
            val cleanHm = hermanoMayorNombre.trim()
            val cleanDesc = descripcion.trim().take(1000)

            require(cleanName.length in 2..100) { "El nombre debe tener entre 2 y 100 caracteres." }
            require(cleanTitular.isNotBlank()) { "Indica la imagen titular." }
            require(cleanSede.isNotBlank()) { "Indica la sede o mapa de Roblox." }
            require(Regex("^#[0-9A-F]{6}$").matches(cleanHex)) { "Color no válido." }
            require(cleanHm.isNotBlank()) { "Indica el nombre del Hermano Mayor." }

            val payload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "titular" to cleanTitular.take(120),
                "sede" to cleanSede.take(120),
                "colorHex" to cleanHex,
                "hermanoMayorNombre" to cleanHm.take(80),
                "descripcion" to cleanDesc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isEdit) {
                db.collection("hermandades").document(existingId).update(payload).await()
            } else {
                val ref = db.collection("hermandades").document()
                docPath = ref.path
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHermandad(hermandadId: String): Result<Unit> {
        val docPath = "hermandades/$hermandadId"
        return try {
            requireUid()
            require(hermandadId.isNotBlank())
            db.collection("hermandades").document(hermandadId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAnnouncement(
        existingId: String?,
        title: String,
        body: String,
        priority: AnnouncementPriority,
        authorName: String
    ): Result<Unit> {
        val isEdit = !existingId.isNullOrBlank()
        var docPath = if (isEdit) "announcements/$existingId" else "announcements"
        return try {
            requireUid()
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            val cleanAuthor = authorName.trim().ifBlank { "Consejo de Hermandades" }.take(80)
            require(cleanTitle.length in 2..120) { "El título debe tener entre 2 y 120 caracteres." }
            require(cleanBody.length in 2..1500) { "El texto del comunicado no puede estar vacío." }

            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "body" to cleanBody,
                "priority" to priority.name,
                "authorName" to cleanAuthor,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isEdit) {
                db.collection("announcements").document(existingId).update(payload).await()
            } else {
                val ref = db.collection("announcements").document()
                docPath = ref.path
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUid()
            require(announcementId.isNotBlank())
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCouncilMember(
        email: String,
        displayName: String,
        role: CouncilRole
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val docId = emailToDocId(cleanEmail)
        val docPath = "council_members/$docId"
        return try {
            requireUid()
            val addedBy = requireVerifiedEmail()
            require(DateUtils.isValidEmail(cleanEmail)) { "Introduce un correo Gmail válido." }
            val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore("@") }.take(100)
            val payload = mapOf(
                "email" to cleanEmail,
                "displayName" to cleanName,
                "role" to role.name,
                "addedByEmail" to addedBy,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("council_members").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeCouncilMember(memberId: String): Result<Unit> {
        val docPath = "council_members/$memberId"
        return try {
            requireUid()
            require(memberId.isNotBlank())
            require(memberId != PRIMARY_ADMIN_DOC_ID) { "No se puede eliminar al Administrador Principal." }
            db.collection("council_members").document(memberId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
