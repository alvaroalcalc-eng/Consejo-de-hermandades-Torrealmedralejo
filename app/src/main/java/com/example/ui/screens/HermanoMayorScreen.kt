package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.EventCategory
import com.example.data.EventRequest
import com.example.data.RequestStatus
import com.example.data.UiState
import com.example.ui.AuthSessionState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyScrollState
import com.example.ui.components.GoogleGmailButton
import com.example.ui.components.SpanishDatePickerModal
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ConsejoThemeExtras

@Composable
fun HermanoMayorScreen(
    session: AuthSessionState,
    myRequestsState: UiState<List<EventRequest>>,
    busy: Boolean,
    isSigningIn: Boolean,
    onSignInClick: () -> Unit,
    onSubmitRequest: (
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onUpdatePending: (
        requestId: String,
        hermandad: String,
        title: String,
        eventDate: String,
        eventTime: String,
        category: EventCategory,
        location: String,
        description: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteRequest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (session !is AuthSessionState.Authenticated) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    "Solicitar evento",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Identifícate con tu Gmail",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            "Para solicitar un acto en el calendario del Consejo y recibir respuesta si es aceptado o rechazado, primero inicia sesión con tu cuenta de Gmail.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GoogleGmailButton(
                            label = stringResource(R.string.btn_sign_in_google),
                            isLoading = isSigningIn,
                            onClick = onSignInClick,
                            testTag = "requests_signin_btn"
                        )
                    }
                }
            }
        }
        return
    }

    var editingRequest by remember { mutableStateOf<EventRequest?>(null) }
    var hermandad by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var eventTime by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(EventCategory.PROCESION) }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val requests = (myRequestsState as? UiState.Success)?.data.orEmpty()
    val rejectedRequests = remember(requests) { requests.filter { it.statusEnum == RequestStatus.RECHAZADO } }

    val canSubmit = hermandad.trim().length >= 2 &&
        title.trim().length >= 2 &&
        description.trim().length >= 5 &&
        eventDate.isNotBlank() &&
        !busy

    fun clearForm() {
        editingRequest = null
        hermandad = ""
        title = ""
        eventDate = DateUtils.todayIso()
        eventTime = ""
        category = EventCategory.PROCESION
        location = ""
        description = ""
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Solicitudes de Evento",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Conectado como ${session.email}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Prominent notice if any request has been rejected
        if (rejectedRequests.isNotEmpty()) {
            item {
                val latest = rejectedRequests.first()
                Surface(
                    color = ConsejoThemeExtras.statusColors.rejectedContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ConsejoThemeExtras.statusColors.rejected.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rejected_notice_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Cancel,
                            contentDescription = null,
                            tint = ConsejoThemeExtras.statusColors.rejected
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (rejectedRequests.size == 1) "Una solicitud ha sido rechazada"
                                else "${rejectedRequests.size} solicitudes han sido rechazadas",
                                style = MaterialTheme.typography.titleSmall,
                                color = ConsejoThemeExtras.statusColors.rejected,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "\"${latest.title}\" (${latest.hermandad}): ${
                                    latest.rejectionReason.ifBlank { "El Consejo no ha podido aprobar este evento para la fecha solicitada." }
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Request submission form
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingRequest != null) "Editar solicitud pendiente" else "Nueva solicitud",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (editingRequest != null) {
                            TextButton(onClick = { clearForm() }) { Text("Cancelar") }
                        }
                    }

                    OutlinedTextField(
                        value = hermandad,
                        onValueChange = { if (it.length <= 100) hermandad = it },
                        label = { Text("Hermandad *") },
                        placeholder = { Text("Ej: Hdad. de la Esperanza") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("req_hermandad_input")
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 120) title = it },
                        label = { Text("Título del acto *") },
                        placeholder = { Text("Ej: Salida Procesional de Cuaresma") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("req_title_input")
                    )

                    DatePickerField(
                        label = "Fecha en el calendario *",
                        dateIso = eventDate,
                        onClick = { showDatePicker = true },
                        testTag = "req_date_picker_field"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = eventTime,
                            onValueChange = { if (it.length <= 10) eventTime = it },
                            label = { Text("Hora") },
                            placeholder = { Text("19:30") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("req_time_input")
                        )
                        OutlinedTextField(
                            value = location,
                            onValueChange = { if (it.length <= 120) location = it },
                            label = { Text("Mapa Roblox") },
                            placeholder = { Text("Servidor / Sede") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f).testTag("req_location_input")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Tipo de evento",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(EventCategory.entries) { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat.shortLabel) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 1500) description = it },
                        label = { Text("Descripción del evento *") },
                        placeholder = { Text("Explica el recorrido, horario estimado, requisitos o detalles...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("req_description_input")
                    )

                    Button(
                        enabled = canSubmit,
                        onClick = {
                            val edit = editingRequest
                            if (edit != null) {
                                onUpdatePending(
                                    edit.id, hermandad, title, eventDate, eventTime, category, location, description
                                ) { clearForm() }
                            } else {
                                onSubmitRequest(
                                    hermandad, title, eventDate, eventTime, category, location, description
                                ) { clearForm() }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("req_submit_btn")
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (editingRequest != null) "Guardar cambios" else "Enviar solicitud al Consejo")
                        }
                    }
                }
            }
        }

        // My submitted requests list
        item {
            Text(
                "Mis solicitudes (${requests.size})",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        when (myRequestsState) {
            UiState.Loading -> {
                item { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                item {
                    Text(
                        myRequestsState.message,
                        color = ConsejoThemeExtras.statusColors.rejected,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is UiState.Success -> {
                if (requests.isEmpty()) {
                    item {
                        EmptyScrollState(
                            title = "Sin solicitudes enviadas",
                            subtitle = "Cuando envíes una solicitud, podrás ver aquí si el Consejo la acepta, modifica o rechaza."
                        )
                    }
                } else {
                    items(requests, key = { it.id }) { req ->
                        MyRequestCard(
                            request = req,
                            onEdit = {
                                editingRequest = req
                                hermandad = req.hermandad
                                title = req.title
                                eventDate = req.eventDate
                                eventTime = req.eventTime
                                category = req.categoryEnum
                                location = req.location
                                description = req.description
                            },
                            onDelete = { onDeleteRequest(req.id) }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        SpanishDatePickerModal(
            initialIsoDate = eventDate,
            onDateSelected = { eventDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun MyRequestCard(
    request: EventRequest,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            when (request.statusEnum) {
                RequestStatus.RECHAZADO -> ConsejoThemeExtras.statusColors.rejected.copy(alpha = 0.4f)
                RequestStatus.ACEPTADO -> ConsejoThemeExtras.statusColors.accepted.copy(alpha = 0.35f)
                RequestStatus.PENDIENTE -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("my_request_card_${request.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(status = request.statusEnum)
                    CategoryBadge(category = request.categoryEnum)
                }
                if (request.statusEnum == RequestStatus.PENDIENTE) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_my_req_${request.id}")) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit), tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("delete_my_req_${request.id}")) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = ConsejoThemeExtras.statusColors.rejected)
                        }
                    }
                }
            }

            Text(request.title, style = MaterialTheme.typography.titleLarge)
            Text(
                "${request.hermandad} · ${DateUtils.formatDisplayDate(request.eventDate)}${if (request.eventTime.isNotBlank()) " · ${request.eventTime}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
            Text(
                request.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Rejection notice
            if (request.statusEnum == RequestStatus.RECHAZADO) {
                Surface(
                    color = ConsejoThemeExtras.statusColors.rejectedContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Cancel,
                            contentDescription = null,
                            tint = ConsejoThemeExtras.statusColors.rejected,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Solicitud rechazada",
                                style = MaterialTheme.typography.labelMedium,
                                color = ConsejoThemeExtras.statusColors.rejected,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                request.rejectionReason.ifBlank { "El Consejo ha rechazado esta solicitud." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Accepted notice (highlighting if Council modified it before accepting)
            if (request.statusEnum == RequestStatus.ACEPTADO) {
                Surface(
                    color = ConsejoThemeExtras.statusColors.acceptedContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            if (request.wasModifiedByCouncil) Icons.Outlined.AutoFixHigh else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = ConsejoThemeExtras.statusColors.accepted,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (request.wasModifiedByCouncil) "Modificada y publicada en el calendario"
                                else "Aceptada y publicada en el calendario",
                                style = MaterialTheme.typography.labelMedium,
                                color = ConsejoThemeExtras.statusColors.accepted,
                                fontWeight = FontWeight.Bold
                            )
                            if (request.councilNotes.isNotBlank()) {
                                Text(
                                    request.councilNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Retirar solicitud") },
            text = { Text("¿Seguro que quieres eliminar \"${request.title}\"?") },
            confirmButton = {
                Button(onClick = { confirmDelete = false; onDelete() }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}
