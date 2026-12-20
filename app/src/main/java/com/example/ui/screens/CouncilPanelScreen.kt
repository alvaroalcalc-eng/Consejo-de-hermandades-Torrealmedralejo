package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.CouncilMember
import com.example.data.CouncilRole
import com.example.data.DateUtils
import com.example.data.EventCategory
import com.example.data.EventRequest
import com.example.data.EventStatus
import com.example.data.Hermandad
import com.example.data.PRIMARY_ADMIN_DOC_ID
import com.example.data.PRIMARY_ADMIN_EMAIL
import com.example.data.PublicEvent
import com.example.data.RequestStatus
import com.example.data.UiState
import com.example.ui.AuthSessionState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DateStampTile
import com.example.ui.components.EmptyScrollState
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.ConsejoThemeExtras

private enum class CouncilTab(val label: String) {
    SOLICITUDES("Solicitudes"),
    EVENTOS("Eventos"),
    COMUNICADOS("Avisos"),
    HERMANDADES("Hermandades"),
    MIEMBROS("Miembros")
}

@Composable
fun CouncilPanelScreen(
    session: AuthSessionState.Authenticated,
    allRequestsState: UiState<List<EventRequest>>,
    publicEventsState: UiState<List<PublicEvent>>,
    announcementsState: UiState<List<Announcement>>,
    hermandadesState: UiState<List<Hermandad>>,
    membersState: UiState<List<CouncilMember>>,
    onAcceptRequest: (EventRequest) -> Unit,
    onModifyAndAccept: (
        EventRequest, String, String, String, String, EventCategory, String, String, String, () -> Unit
    ) -> Unit,
    onRejectRequest: (String, String, () -> Unit) -> Unit,
    onDeleteRequest: (String) -> Unit,
    onSaveEvent: (String?, String, String, String, String, EventCategory, String, String, String, EventStatus, () -> Unit) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveAnnouncement: (String?, String, String, AnnouncementPriority, String, () -> Unit) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onSaveHermandad: (String?, String, String, String, String, String, String, () -> Unit) -> Unit,
    onDeleteHermandad: (String) -> Unit,
    onAddMember: (String, String, CouncilRole, () -> Unit) -> Unit,
    onRemoveMember: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(CouncilTab.SOLICITUDES) }
    var reqFilter by remember { mutableStateOf<RequestStatus?>(RequestStatus.PENDIENTE) }

    var modifyingRequest by remember { mutableStateOf<EventRequest?>(null) }
    var rejectingRequest by remember { mutableStateOf<EventRequest?>(null) }
    var showEventEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<PublicEvent?>(null) }
    var showAnnouncementEditor by remember { mutableStateOf(false) }
    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var showHermandadEditor by remember { mutableStateOf(false) }
    var editingHermandad by remember { mutableStateOf<Hermandad?>(null) }
    var showAddMember by remember { mutableStateOf(false) }

    val allRequests = (allRequestsState as? UiState.Success)?.data.orEmpty()
    val allEvents = (publicEventsState as? UiState.Success)?.data.orEmpty()
    val allAnnouncements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val allHermandades = (hermandadesState as? UiState.Success)?.data.orEmpty()
    val allMembers = (membersState as? UiState.Success)?.data.orEmpty()

    val pendingCount = allRequests.count { it.statusEnum == RequestStatus.PENDIENTE }
    val rejectedCount = allRequests.count { it.statusEnum == RequestStatus.RECHAZADO }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Panel de Gestión",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Sesión autorizada: ${session.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // KPI ribbon
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiCard("Pendientes", pendingCount.toString(), ConsejoThemeExtras.statusColors.pending, Modifier.weight(1f))
                KpiCard("Publicados", allEvents.size.toString(), ConsejoThemeExtras.statusColors.accepted, Modifier.weight(1f))
                KpiCard("Rechazadas", rejectedCount.toString(), ConsejoThemeExtras.statusColors.rejected, Modifier.weight(1f))
                KpiCard("Hdad.", allHermandades.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }

        // Sub-navigation chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CouncilTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        leadingIcon = {
                            Icon(
                                when (tab) {
                                    CouncilTab.SOLICITUDES -> Icons.Outlined.Inbox
                                    CouncilTab.EVENTOS -> Icons.Outlined.Event
                                    CouncilTab.COMUNICADOS -> Icons.Outlined.Campaign
                                    CouncilTab.HERMANDADES -> Icons.Outlined.Shield
                                    CouncilTab.MIEMBROS -> Icons.Outlined.Group
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("council_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (activeTab) {
            CouncilTab.SOLICITUDES -> {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = reqFilter == null,
                                onClick = { reqFilter = null },
                                label = { Text("Todas (${allRequests.size})") }
                            )
                        }
                        items(RequestStatus.entries) { st ->
                            val cnt = allRequests.count { it.statusEnum == st }
                            FilterChip(
                                selected = reqFilter == st,
                                onClick = { reqFilter = st },
                                label = { Text("${st.label} ($cnt)") }
                            )
                        }
                    }
                }
                val shown = allRequests.filter { reqFilter == null || it.statusEnum == reqFilter }
                if (shown.isEmpty()) {
                    item {
                        EmptyScrollState(
                            title = "Sin solicitudes aquí",
                            subtitle = "No hay peticiones en este estado ahora mismo."
                        )
                    }
                } else {
                    items(shown, key = { it.id }) { req ->
                        CouncilRequestCard(
                            request = req,
                            onAccept = { onAcceptRequest(req) },
                            onModify = { modifyingRequest = req },
                            onReject = { rejectingRequest = req },
                            onDelete = { onDeleteRequest(req.id) }
                        )
                    }
                }
            }

            CouncilTab.EVENTOS -> {
                item {
                    Button(
                        onClick = { editingEvent = null; showEventEditor = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("council_add_event_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Crear evento oficial en el calendario")
                    }
                }
                if (allEvents.isEmpty()) {
                    item {
                        EmptyScrollState(
                            title = "Sin eventos publicados",
                            subtitle = "Acepta solicitudes o añade un acto oficial directamente."
                        )
                    }
                } else {
                    items(allEvents, key = { it.id }) { ev ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DateStampTile(eventDate = ev.eventDate)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(ev.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(ev.hermandad, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    CategoryBadge(category = ev.categoryEnum)
                                }
                                Row {
                                    IconButton(onClick = { editingEvent = ev; showEventEditor = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit))
                                    }
                                    IconButton(onClick = { onDeleteEvent(ev.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = ConsejoThemeExtras.statusColors.rejected)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CouncilTab.COMUNICADOS -> {
                item {
                    Button(
                        onClick = { editingAnnouncement = null; showAnnouncementEditor = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("council_add_announcement_btn")
                    ) {
                        Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Publicar comunicado oficial")
                    }
                }
                if (allAnnouncements.isEmpty()) {
                    item {
                        EmptyScrollState(
                            title = "Sin comunicados",
                            subtitle = "Los avisos que publiques aparecerán destacados en el calendario público."
                        )
                    }
                } else {
                    items(allAnnouncements, key = { it.id }) { a ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "${a.priorityEnum.label.uppercase()} · ${a.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (a.priorityEnum == AnnouncementPriority.URGENTE) ConsejoThemeExtras.statusColors.rejected else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(a.body, style = MaterialTheme.typography.bodyMedium)
                                    Text("Firma: ${a.authorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row {
                                    IconButton(onClick = { editingAnnouncement = a; showAnnouncementEditor = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit))
                                    }
                                    IconButton(onClick = { onDeleteAnnouncement(a.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = ConsejoThemeExtras.statusColors.rejected)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CouncilTab.HERMANDADES -> {
                item {
                    Button(
                        onClick = { editingHermandad = null; showHermandadEditor = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("council_add_hermandad_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Registrar hermandad")
                    }
                }
                if (allHermandades.isEmpty()) {
                    item {
                        EmptyScrollState(
                            title = "Sin hermandades dadas de alta",
                            subtitle = "Añade las hermandades oficiales del servidor de Roblox."
                        )
                    }
                } else {
                    items(allHermandades, key = { it.id }) { h ->
                        val accent = parseColorSafe(h.colorHex)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${h.titular} · HM: ${h.hermanoMayorNombre}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row {
                                    IconButton(onClick = { editingHermandad = h; showHermandadEditor = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.cd_edit))
                                    }
                                    IconButton(onClick = { onDeleteHermandad(h.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = ConsejoThemeExtras.statusColors.rejected)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CouncilTab.MIEMBROS -> {
                item {
                    Button(
                        onClick = { showAddMember = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("council_add_member_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Autorizar nuevo correo Gmail")
                    }
                }
                // Protected primary founder admin card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Administrador Principal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(PRIMARY_ADMIN_EMAIL, style = MaterialTheme.typography.bodySmall)
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    "PROTEGIDO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                items(allMembers.filter { it.id != PRIMARY_ADMIN_DOC_ID }, key = { it.id }) { m ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.displayName, style = MaterialTheme.typography.titleMedium)
                                Text("${m.email} · ${m.roleEnum.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = { onRemoveMember(m.id) },
                                modifier = Modifier.testTag("remove_member_${m.id}")
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = ConsejoThemeExtras.statusColors.rejected)
                            }
                        }
                    }
                }
            }
        }
    }

    modifyingRequest?.let { req ->
        ModifyAndAcceptDialog(
            request = req,
            onConfirm = { h, t, d, tm, c, loc, desc, notes ->
                onModifyAndAccept(req, h, t, d, tm, c, loc, desc, notes) {
                    modifyingRequest = null
                }
            },
            onDismiss = { modifyingRequest = null }
        )
    }

    rejectingRequest?.let { req ->
        RejectRequestDialog(
            requestTitle = req.title,
            onConfirm = { reason ->
                onRejectRequest(req.id, reason) { rejectingRequest = null }
            },
            onDismiss = { rejectingRequest = null }
        )
    }

    if (showEventEditor) {
        EventEditorDialog(
            initial = editingEvent,
            onConfirm = { t, h, d, tm, c, loc, desc, note, st ->
                onSaveEvent(editingEvent?.id, t, h, d, tm, c, loc, desc, note, st) {
                    showEventEditor = false
                    editingEvent = null
                }
            },
            onDismiss = { showEventEditor = false; editingEvent = null }
        )
    }

    if (showAnnouncementEditor) {
        AnnouncementEditorDialog(
            defaultAuthor = session.displayName,
            initial = editingAnnouncement,
            onConfirm = { t, b, p, a ->
                onSaveAnnouncement(editingAnnouncement?.id, t, b, p, a) {
                    showAnnouncementEditor = false
                    editingAnnouncement = null
                }
            },
            onDismiss = { showAnnouncementEditor = false; editingAnnouncement = null }
        )
    }

    if (showHermandadEditor) {
        HermandadEditorDialog(
            initial = editingHermandad,
            onConfirm = { n, tit, sede, hex, hm, desc ->
                onSaveHermandad(editingHermandad?.id, n, tit, sede, hex, hm, desc) {
                    showHermandadEditor = false
                    editingHermandad = null
                }
            },
            onDismiss = { showHermandadEditor = false; editingHermandad = null }
        )
    }

    if (showAddMember) {
        AddCouncilMemberDialog(
            onConfirm = { email, name, role ->
                onAddMember(email, name, role) { showAddMember = false }
            },
            onDismiss = { showAddMember = false }
        )
    }
}

@Composable
private fun KpiCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CouncilRequestCard(
    request: EventRequest,
    onAccept: () -> Unit,
    onModify: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("council_request_card_${request.id}")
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(status = request.statusEnum)
                    CategoryBadge(category = request.categoryEnum)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(request.title, style = MaterialTheme.typography.titleLarge)
            Text(
                "${request.hermandad} · ${DateUtils.formatDisplayDate(request.eventDate)}${if (request.eventTime.isNotBlank()) " · ${request.eventTime}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Solicitante: ${request.requesterName} (${request.requesterEmail})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                request.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (request.statusEnum == RequestStatus.RECHAZADO && request.rejectionReason.isNotBlank()) {
                Surface(
                    color = ConsejoThemeExtras.statusColors.rejectedContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Motivo: ${request.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ConsejoThemeExtras.statusColors.rejected,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (request.statusEnum == RequestStatus.PENDIENTE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = ConsejoThemeExtras.statusColors.accepted),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("accept_req_btn_${request.id}")
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Aceptar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onModify,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("modify_req_btn_${request.id}")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Editar", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ConsejoThemeExtras.statusColors.rejected),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).testTag("reject_req_btn_${request.id}")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rechazar", maxLines = 1)
                    }
                }
            } else if (request.statusEnum == RequestStatus.ACEPTADO) {
                OutlinedButton(
                    onClick = onModify,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Modificar evento publicado")
                }
            }
        }
    }
}
