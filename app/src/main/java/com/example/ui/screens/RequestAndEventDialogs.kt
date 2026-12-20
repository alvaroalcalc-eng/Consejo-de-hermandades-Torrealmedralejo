package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.CouncilRole
import com.example.data.DateUtils
import com.example.data.EventCategory
import com.example.data.EventRequest
import com.example.data.EventStatus
import com.example.data.Hermandad
import com.example.data.PublicEvent
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DatePickerField
import com.example.ui.components.SpanishDatePickerModal
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.ConsejoThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailSheet(
    event: PublicEvent,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryBadge(category = event.categoryEnum)
                    if (event.statusEnum == EventStatus.CANCELADO) {
                        Surface(
                            color = ConsejoThemeExtras.statusColors.rejectedContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "CANCELADO",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConsejoThemeExtras.statusColors.rejected,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }
            Text(event.title, style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(event.hermandad, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(DateUtils.formatDisplayDate(event.eventDate), style = MaterialTheme.typography.bodyLarge)
            }
            if (event.eventTime.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(event.eventTime, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (event.location.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(event.location, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    event.description,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }
            if (event.councilNote.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "NOTA DEL CONSEJO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            event.councilNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RejectRequestDialog(
    requestTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rechazar solicitud", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "El solicitante de \"$requestTitle\" verá este mensaje de rechazo inmediatamente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 600) reason = it },
                    label = { Text("Motivo del rechazo (opcional)") },
                    placeholder = { Text("Ej: Coincide con otra salida oficial...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reject_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = ConsejoThemeExtras.statusColors.rejected),
                modifier = Modifier.testTag("confirm_reject_btn")
            ) {
                Text("Rechazar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ModifyAndAcceptDialog(
    request: EventRequest,
    onConfirm: (
        hermandad: String,
        title: String,
        date: String,
        time: String,
        category: EventCategory,
        location: String,
        description: String,
        councilNotes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var hermandad by remember { mutableStateOf(request.hermandad) }
    var title by remember { mutableStateOf(request.title) }
    var eventDate by remember { mutableStateOf(request.eventDate) }
    var eventTime by remember { mutableStateOf(request.eventTime) }
    var category by remember { mutableStateOf(request.categoryEnum) }
    var location by remember { mutableStateOf(request.location) }
    var description by remember { mutableStateOf(request.description) }
    var councilNotes by remember { mutableStateOf(request.councilNotes) }
    var showDatePicker by remember { mutableStateOf(false) }

    val canSubmit = hermandad.trim().length >= 2 &&
        title.trim().length >= 2 &&
        description.trim().length >= 5 &&
        eventDate.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modificar y aceptar", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = hermandad,
                    onValueChange = { hermandad = it },
                    label = { Text("Hermandad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título del acto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(
                    label = "Fecha en el calendario",
                    dateIso = eventDate,
                    onClick = { showDatePicker = true },
                    testTag = "modify_date_field"
                )
                OutlinedTextField(
                    value = eventTime,
                    onValueChange = { eventTime = it },
                    label = { Text("Hora (ej: 19:30)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Mapa / Servidor Roblox") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = councilNotes,
                    onValueChange = { councilNotes = it },
                    label = { Text("Nota del Consejo para el solicitante") },
                    placeholder = { Text("Ej: Se ajustó el horario...") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                onClick = {
                    onConfirm(hermandad, title, eventDate, eventTime, category, location, description, councilNotes)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ConsejoThemeExtras.statusColors.accepted),
                modifier = Modifier.testTag("confirm_modify_accept_btn")
            ) {
                Text("Guardar y aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (showDatePicker) {
        SpanishDatePickerModal(
            initialIsoDate = eventDate,
            onDateSelected = { eventDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun EventEditorDialog(
    initial: PublicEvent?,
    onConfirm: (
        title: String,
        hermandad: String,
        date: String,
        time: String,
        category: EventCategory,
        location: String,
        description: String,
        councilNote: String,
        status: EventStatus
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var hermandad by remember { mutableStateOf(initial?.hermandad.orEmpty()) }
    var eventDate by remember { mutableStateOf(initial?.eventDate?.ifBlank { DateUtils.todayIso() } ?: DateUtils.todayIso()) }
    var eventTime by remember { mutableStateOf(initial?.eventTime.orEmpty()) }
    var category by remember { mutableStateOf(initial?.categoryEnum ?: EventCategory.PROCESION) }
    var location by remember { mutableStateOf(initial?.location.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var councilNote by remember { mutableStateOf(initial?.councilNote.orEmpty()) }
    var status by remember { mutableStateOf(initial?.statusEnum ?: EventStatus.PUBLICADO) }
    var showDatePicker by remember { mutableStateOf(false) }

    val canSubmit = title.trim().length >= 2 && hermandad.trim().length >= 2 && description.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "Nuevo evento oficial" else "Editar evento",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título del evento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_editor_title")
                )
                OutlinedTextField(
                    value = hermandad,
                    onValueChange = { hermandad = it },
                    label = { Text("Hermandad u organizador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_editor_hermandad")
                )
                DatePickerField(
                    label = "Fecha",
                    dateIso = eventDate,
                    onClick = { showDatePicker = true },
                    testTag = "event_editor_date"
                )
                OutlinedTextField(
                    value = eventTime,
                    onValueChange = { eventTime = it },
                    label = { Text("Hora (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                if (initial != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EventStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Mapa / Servidor Roblox") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("event_editor_desc")
                )
                OutlinedTextField(
                    value = councilNote,
                    onValueChange = { councilNote = it },
                    label = { Text("Nota oficial (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                onClick = { onConfirm(title, hermandad, eventDate, eventTime, category, location, description, councilNote, status) },
                modifier = Modifier.testTag("event_editor_save_btn")
            ) {
                Text("Publicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (showDatePicker) {
        SpanishDatePickerModal(
            initialIsoDate = eventDate,
            onDateSelected = { eventDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun HermandadEditorDialog(
    initial: Hermandad?,
    onConfirm: (name: String, titular: String, sede: String, colorHex: String, hm: String, desc: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = listOf("#6E1423", "#263459", "#1A6B3F", "#9C721D", "#4A235A", "#2C3E50")
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var titular by remember { mutableStateOf(initial?.titular.orEmpty()) }
    var sede by remember { mutableStateOf(initial?.sede.orEmpty()) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: palette.first()) }
    var hm by remember { mutableStateOf(initial?.hermanoMayorNombre.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.descripcion.orEmpty()) }

    val canSubmit = name.trim().length >= 2 && titular.isNotBlank() && sede.isNotBlank() && hm.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva hermandad" else "Editar hermandad", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre oficial") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = titular, onValueChange = { titular = it }, label = { Text("Titular / Advocación") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sede, onValueChange = { sede = it }, label = { Text("Sede / Mapa de Roblox") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hm, onValueChange = { hm = it }, label = { Text("Hermano Mayor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Reseña breve") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                Text("Color corporativo", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    palette.forEach { hex ->
                        val col = parseColorSafe(hex)
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(col)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier.border(1.dp, Color.White, CircleShape)
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = canSubmit, onClick = { onConfirm(name, titular, sede, colorHex, hm, desc) }) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AnnouncementEditorDialog(
    defaultAuthor: String,
    initial: Announcement?,
    onConfirm: (title: String, body: String, priority: AnnouncementPriority, author: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember { mutableStateOf(initial?.body.orEmpty()) }
    var priority by remember { mutableStateOf(initial?.priorityEnum ?: AnnouncementPriority.NORMAL) }
    var author by remember { mutableStateOf(initial?.authorName ?: defaultAuthor) }

    val canSubmit = title.trim().length >= 2 && body.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Publicar comunicado" else "Editar comunicado", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titular") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Mensaje oficial") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Firma / Cargo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnouncementPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = canSubmit, onClick = { onConfirm(title, body, priority, author) }) {
                Text("Publicar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun AddCouncilMemberDialog(
    onConfirm: (email: String, displayName: String, role: CouncilRole) -> Unit,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(CouncilRole.MIEMBRO) }
    val valid = DateUtils.isValidEmail(email)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Autorizar correo Gmail", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Esta cuenta podrá acceder al panel de gestión del Consejo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo Gmail") },
                    placeholder = { Text("nombre@gmail.com") },
                    singleLine = true,
                    isError = email.isNotBlank() && !valid,
                    modifier = Modifier.fillMaxWidth().testTag("add_member_email_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Nombre o cargo") },
                    placeholder = { Text("Ej: Secretario / Vocal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_member_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CouncilRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(if (r == CouncilRole.ADMIN) "Admin" else "Miembro") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                onClick = { onConfirm(email, displayName, role) },
                modifier = Modifier.testTag("confirm_add_member_btn")
            ) {
                Text("Autorizar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
