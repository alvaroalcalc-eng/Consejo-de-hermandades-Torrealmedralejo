package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.ConsejoRepository
import com.example.data.CouncilMember
import com.example.data.CouncilRole
import com.example.data.EventCategory
import com.example.data.EventRequest
import com.example.data.EventStatus
import com.example.data.Hermandad
import com.example.data.PublicEvent
import com.example.data.UiState
import com.example.data.friendlyErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthSessionState {
    data object Unauthenticated : AuthSessionState
    data class Authenticated(
        val uid: String,
        val email: String,
        val displayName: String,
        val isCouncilMember: Boolean,
        val roleChecked: Boolean
    ) : AuthSessionState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ConsejoViewModel(
    private val repository: ConsejoRepository
) : ViewModel() {

    private val _session = MutableStateFlow<AuthSessionState>(AuthSessionState.Unauthenticated)
    val session: StateFlow<AuthSessionState> = _session.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun <T> Flow<List<T>>.asUiState(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    // Public streams (zero PII)
    val publicEvents: StateFlow<UiState<List<PublicEvent>>> =
        repository.observePublicEvents().asUiState("public_events")

    val hermandades: StateFlow<UiState<List<Hermandad>>> =
        repository.observeHermandades().asUiState("hermandades")

    val announcements: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements().asUiState("announcements")

    // Strictly auth-gated private stream: own requests
    val myRequests: StateFlow<UiState<List<EventRequest>>> =
        _session.flatMapLatest { state ->
            when (state) {
                is AuthSessionState.Authenticated ->
                    repository.observeMyRequests(state.uid)
                        .map<List<EventRequest>, UiState<List<EventRequest>>> { UiState.Success(it) }
                        .catch { error ->
                            val fsError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsError == null && error is CancellationException) throw error
                            emit(UiState.Error(friendlyErrorMessage(fsError ?: error)))
                        }
                AuthSessionState.Unauthenticated -> flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    // Strictly council-gated stream: all requests
    val allRequests: StateFlow<UiState<List<EventRequest>>> =
        _session.flatMapLatest { state ->
            if (state is AuthSessionState.Authenticated && state.roleChecked && state.isCouncilMember) {
                repository.observeAllRequests(state.uid)
                    .map<List<EventRequest>, UiState<List<EventRequest>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        emit(UiState.Error(friendlyErrorMessage(fsError ?: error)))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    // Strictly council-gated stream: authorized council members
    val councilMembers: StateFlow<UiState<List<CouncilMember>>> =
        _session.flatMapLatest { state ->
            if (state is AuthSessionState.Authenticated && state.roleChecked && state.isCouncilMember) {
                repository.observeCouncilMembers(state.uid)
                    .map<List<CouncilMember>, UiState<List<CouncilMember>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        emit(UiState.Error(friendlyErrorMessage(fsError ?: error)))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    val pendingCount: StateFlow<Int> =
        combine(allRequests, session) { reqState, s ->
            if (s is AuthSessionState.Authenticated && s.isCouncilMember && reqState is UiState.Success) {
                reqState.data.count { it.status == "PENDIENTE" }
            } else 0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    fun syncAuthUser(uid: String?, email: String?, displayName: String?) {
        if (uid.isNullOrBlank() || email.isNullOrBlank()) {
            _session.value = AuthSessionState.Unauthenticated
            return
        }
        val current = _session.value
        if (current is AuthSessionState.Authenticated && current.uid == uid && current.roleChecked) {
            return
        }
        val cleanEmail = email.trim().lowercase()
        val cleanName = displayName?.trim()?.takeIf { it.isNotBlank() } ?: cleanEmail.substringBefore("@")
        _session.value = AuthSessionState.Authenticated(
            uid = uid,
            email = cleanEmail,
            displayName = cleanName,
            isCouncilMember = false,
            roleChecked = false
        )
        viewModelScope.launch {
            val allowed = repository.checkIsCouncilMember(cleanEmail)
            val latest = _session.value
            if (latest is AuthSessionState.Authenticated && latest.uid == uid) {
                _session.value = latest.copy(isCouncilMember = allowed, roleChecked = true)
            }
        }
    }

    fun recheckCouncilRole() {
        val current = _session.value as? AuthSessionState.Authenticated ?: return
        viewModelScope.launch {
            val allowed = repository.checkIsCouncilMember(current.email)
            val latest = _session.value
            if (latest is AuthSessionState.Authenticated && latest.uid == current.uid) {
                _session.value = latest.copy(isCouncilMember = allowed, roleChecked = true)
            }
        }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val result = block()
                if (result.isSuccess) {
                    _messages.tryEmit(successMessage)
                    onSuccess()
                } else {
                    val err = result.exceptionOrNull()
                    _messages.tryEmit(
                        if (err is IllegalArgumentException || err is IllegalStateException) {
                            err.message ?: "Revisa los datos introducidos."
                        } else if (err != null) {
                            friendlyErrorMessage(err)
                        } else {
                            "No se pudo completar la operación."
                        }
                    )
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun submitEventRequest(
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = "Solicitud enviada al Consejo correctamente.",
            block = {
                repository.submitEventRequest(
                    hermandad, title, eventDate, eventTime, category, location, description
                )
            },
            onSuccess = onSuccess
        )
    }

    fun updateOwnPendingRequest(
        requestId: String,
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = "Solicitud actualizada.",
            block = {
                repository.updateOwnPendingRequest(
                    requestId, hermandad, title, eventDate, eventTime, category, location, description
                )
            },
            onSuccess = onSuccess
        )
    }

    fun deleteRequest(requestId: String) {
        runMutation(
            successMessage = "Solicitud eliminada.",
            block = { repository.deleteRequest(requestId) }
        )
    }

    fun acceptRequest(request: EventRequest) {
        runMutation(
            successMessage = "Solicitud aceptada y añadida al calendario público.",
            block = { repository.acceptAndPublishRequest(request = request) }
        )
    }

    fun modifyAndAcceptRequest(
        request: EventRequest,
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        councilNotes: String,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = "Cambios guardados y evento publicado en el calendario.",
            block = {
                repository.acceptAndPublishRequest(
                    request = request,
                    editedHermandad = hermandad,
                    editedTitle = title,
                    editedDate = eventDate,
                    editedTime = eventTime,
                    editedCategory = category,
                    editedLocation = location,
                    editedDescription = description,
                    councilNotes = councilNotes,
                    markAsModified = true
                )
            },
            onSuccess = onSuccess
        )
    }

    fun rejectRequest(requestId: String, reason: String, onSuccess: () -> Unit) {
        runMutation(
            successMessage = "Solicitud rechazada. El solicitante verá tu mensaje.",
            block = { repository.rejectRequest(requestId, reason) },
            onSuccess = onSuccess
        )
    }

    fun savePublicEvent(
        existingId: String?,
        title: String,
        hermandad: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        councilNote: String,
        status: EventStatus,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = if (existingId.isNullOrBlank()) "Evento publicado en el calendario." else "Evento actualizado.",
            block = {
                repository.savePublicEvent(
                    existingId, title, hermandad, eventDate, eventTime, category, location, description, councilNote, status
                )
            },
            onSuccess = onSuccess
        )
    }

    fun deletePublicEvent(eventId: String) {
        runMutation(
            successMessage = "Evento eliminado del calendario.",
            block = { repository.deletePublicEvent(eventId) }
        )
    }

    fun saveHermandad(
        existingId: String?,
        name: String,
        titular: String,
        sede: String,
        colorHex: String,
        hermanoMayorNombre: String,
        descripcion: String,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = if (existingId.isNullOrBlank()) "Hermandad añadida." else "Hermandad actualizada.",
            block = {
                repository.saveHermandad(existingId, name, titular, sede, colorHex, hermanoMayorNombre, descripcion)
            },
            onSuccess = onSuccess
        )
    }

    fun deleteHermandad(hermandadId: String) {
        runMutation(
            successMessage = "Hermandad eliminada.",
            block = { repository.deleteHermandad(hermandadId) }
        )
    }

    fun saveAnnouncement(
        existingId: String?,
        title: String,
        body: String,
        priority: AnnouncementPriority,
        authorName: String,
        onSuccess: () -> Unit
    ) {
        runMutation(
            successMessage = if (existingId.isNullOrBlank()) "Comunicado publicado." else "Comunicado actualizado.",
            block = { repository.saveAnnouncement(existingId, title, body, priority, authorName) },
            onSuccess = onSuccess
        )
    }

    fun deleteAnnouncement(announcementId: String) {
        runMutation(
            successMessage = "Comunicado eliminado.",
            block = { repository.deleteAnnouncement(announcementId) }
        )
    }

    fun addCouncilMember(email: String, displayName: String, role: CouncilRole, onSuccess: () -> Unit) {
        runMutation(
            successMessage = "Correo autorizado añadido al Consejo.",
            block = { repository.addCouncilMember(email, displayName, role) },
            onSuccess = onSuccess
        )
    }

    fun removeCouncilMember(memberId: String) {
        runMutation(
            successMessage = "Permiso revocado.",
            block = { repository.removeCouncilMember(memberId) }
        )
    }

    private companion object {
        const val TAG = "ConsejoVM"
    }
}
