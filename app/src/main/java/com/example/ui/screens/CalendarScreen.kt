package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.DateUtils
import com.example.data.EventCategory
import com.example.data.EventStatus
import com.example.data.PublicEvent
import com.example.data.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.ConsejoCalendarGrid
import com.example.ui.components.DateStampTile
import com.example.ui.components.EmptyScrollState
import com.example.ui.theme.ConsejoThemeExtras
import java.util.Calendar

@Composable
fun CalendarScreen(
    eventsState: UiState<List<PublicEvent>>,
    announcementsState: UiState<List<Announcement>>,
    onOpenRequestFlow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDateIso by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf<EventCategory?>(null) }
    var selectedEvent by remember { mutableStateOf<PublicEvent?>(null) }

    val allEvents = (eventsState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()

    val eventCountsByDate = remember(allEvents, selectedCategory) {
        allEvents
            .filter { selectedCategory == null || it.categoryEnum == selectedCategory }
            .groupingBy { it.eventDate }
            .eachCount()
    }

    val currentMonthKey = DateUtils.formatYearMonthKey(displayYear, displayMonth)
    val filteredEvents = remember(allEvents, selectedDateIso, selectedCategory, currentMonthKey) {
        allEvents.filter { ev ->
            val catOk = selectedCategory == null || ev.categoryEnum == selectedCategory
            val dateOk = if (selectedDateIso != null) {
                ev.eventDate == selectedDateIso
            } else {
                ev.eventDate.startsWith(currentMonthKey) || ev.eventDate >= DateUtils.todayIso()
            }
            catOk && dateOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial hero banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_consejo),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.20f),
                                    ConsejoThemeExtras.statusColors.heroOverlayDeep.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(50.dp),
                        border = BorderStroke(1.dp, ConsejoThemeExtras.statusColors.goldAccent.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = ConsejoThemeExtras.statusColors.goldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "CALENDARIO PÚBLICO · ROBLOX",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.brand_full_title),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            maxLines = 2
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${allEvents.size} actos publicados",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Button(
                                onClick = onOpenRequestFlow,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ConsejoThemeExtras.statusColors.goldAccent,
                                    contentColor = Color(0xFF2B1C02)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("hero_request_event_btn")
                            ) {
                                Icon(Icons.Outlined.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Solicitar acto", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Official Council Announcements
        if (announcements.isNotEmpty()) {
            item {
                val latest = announcements.first()
                val isUrgent = latest.priorityEnum == AnnouncementPriority.URGENTE
                Surface(
                    color = if (isUrgent) ConsejoThemeExtras.statusColors.rejectedContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isUrgent) ConsejoThemeExtras.statusColors.rejected.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Campaign,
                            contentDescription = null,
                            tint = if (isUrgent) ConsejoThemeExtras.statusColors.rejected else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${latest.priorityEnum.label.uppercase()} · ${latest.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isUrgent) ConsejoThemeExtras.statusColors.rejected else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = latest.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "— ${latest.authorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Interactive Monthly Calendar Grid
        item {
            ConsejoCalendarGrid(
                displayYear = displayYear,
                displayMonthZeroIndexed = displayMonth,
                selectedDateIso = selectedDateIso,
                eventCountsByDate = eventCountsByDate,
                onPreviousMonth = {
                    if (displayMonth == 0) {
                        displayMonth = 11
                        displayYear -= 1
                    } else {
                        displayMonth -= 1
                    }
                    selectedDateIso = null
                },
                onNextMonth = {
                    if (displayMonth == 11) {
                        displayMonth = 0
                        displayYear += 1
                    } else {
                        displayMonth += 1
                    }
                    selectedDateIso = null
                },
                onSelectDate = { iso ->
                    selectedDateIso = if (selectedDateIso == iso) null else iso
                }
            )
        }

        // Category filters
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Todos") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("filter_cat_all")
                    )
                }
                items(EventCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.shortLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("filter_cat_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedDateIso != null) {
                            "Actos del ${DateUtils.formatDisplayDate(selectedDateIso!!)}"
                        } else {
                            "Próximos actos y cultos"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                AnimatedVisibility(visible = selectedDateIso != null) {
                    TextButton(
                        onClick = { selectedDateIso = null },
                        modifier = Modifier.testTag("clear_date_filter_btn")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ver todos")
                    }
                }
            }
        }

        // Events List
        when (eventsState) {
            UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = ConsejoThemeExtras.statusColors.rejectedContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = eventsState.message,
                            color = ConsejoThemeExtras.statusColors.rejected,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (filteredEvents.isEmpty()) {
                    item {
                        EmptyScrollState(
                            title = if (selectedDateIso != null) "Sin actos en esta fecha" else "El calendario aguarda actos",
                            subtitle = if (selectedDateIso != null) {
                                "No hay eventos publicados para este día. Selecciona otra fecha o solicita un acto desde tu hermandad."
                            } else {
                                "Cuando el Consejo apruebe las solicitudes de las hermandades, aparecerán aquí automáticamente."
                            },
                            actionLabel = "Solicitar evento",
                            onAction = onOpenRequestFlow
                        )
                    }
                } else {
                    items(filteredEvents, key = { it.id }) { event ->
                        PublicEventCard(
                            event = event,
                            onClick = { selectedEvent = event }
                        )
                    }
                }
            }
        }
    }

    selectedEvent?.let { ev ->
        EventDetailSheet(
            event = ev,
            onDismiss = { selectedEvent = null }
        )
    }
}

@Composable
private fun PublicEventCard(
    event: PublicEvent,
    onClick: () -> Unit
) {
    val isCancelled = event.statusEnum == EventStatus.CANCELADO
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("public_event_card_${event.id}"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
        border = BorderStroke(
            1.dp,
            if (isCancelled) ConsejoThemeExtras.statusColors.rejected.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            DateStampTile(
                eventDate = event.eventDate,
                accentColor = if (isCancelled) ConsejoThemeExtras.statusColors.rejected else MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = event.categoryEnum)
                    if (isCancelled) {
                        Surface(
                            color = ConsejoThemeExtras.statusColors.rejectedContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "CANCELADO",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConsejoThemeExtras.statusColors.rejected,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.hermandad,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (event.eventTime.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                            Text(event.eventTime, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (event.location.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                event.location,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
