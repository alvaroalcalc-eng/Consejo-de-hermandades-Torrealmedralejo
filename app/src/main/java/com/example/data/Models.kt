package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val PRIMARY_ADMIN_EMAIL = "alvaroalcalc@gmail.com"
const val PRIMARY_ADMIN_DOC_ID = "alvaroalcalc_gmail_com"

fun emailToDocId(email: String): String =
    email.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_")

enum class AccessRole(val label: String) {
    HERMANO_MAYOR("Hermano Mayor"),
    MIEMBRO("Miembro del Consejo")
}

enum class EventCategory(val label: String, val shortLabel: String) {
    PROCESION("Procesión", "Procesión"),
    CULTO("Culto", "Culto"),
    ENSAYO("Ensayo", "Ensayo"),
    CABILDO("Cabildo", "Cabildo"),
    EXTRAORDINARIA("Salida Extraordinaria", "Extraord."),
    OTRO("Otro acto", "Otro");

    companion object {
        fun fromRaw(raw: String?): EventCategory =
            entries.firstOrNull { it.name == raw } ?: OTRO
    }
}

enum class RequestStatus(val label: String) {
    PENDIENTE("Pendiente"),
    ACEPTADO("Aceptado"),
    RECHAZADO("Rechazado");

    companion object {
        fun fromRaw(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDIENTE
    }
}

enum class EventStatus(val label: String) {
    PUBLICADO("Publicado"),
    CANCELADO("Cancelado");

    companion object {
        fun fromRaw(raw: String?): EventStatus =
            entries.firstOrNull { it.name == raw } ?: PUBLICADO
    }
}

enum class AnnouncementPriority(val label: String) {
    NORMAL("Aviso oficial"),
    URGENTE("Urgente");

    companion object {
        fun fromRaw(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class CouncilRole(val label: String) {
    ADMIN("Administrador Principal"),
    MIEMBRO("Miembro del Consejo");

    companion object {
        fun fromRaw(raw: String?): CouncilRole =
            entries.firstOrNull { it.name == raw } ?: MIEMBRO
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PublicEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val hermandad: String = "",
    val eventDate: String = "",
    val eventTime: String = "",
    val category: String = EventCategory.PROCESION.name,
    val location: String = "",
    val description: String = "",
    val councilNote: String = "",
    val sourceRequestId: String = "",
    val status: String = EventStatus.PUBLICADO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: EventCategory get() = EventCategory.fromRaw(category)
    val statusEnum: EventStatus get() = EventStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class EventRequest(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val requesterEmail: String = "",
    val requesterName: String = "",
    val hermandad: String = "",
    val title: String = "",
    val eventDate: String = "",
    val eventTime: String = "",
    val category: String = EventCategory.PROCESION.name,
    val location: String = "",
    val description: String = "",
    val status: String = RequestStatus.PENDIENTE.name,
    val rejectionReason: String = "",
    val councilNotes: String = "",
    val publishedEventId: String = "",
    val wasModifiedByCouncil: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: EventCategory get() = EventCategory.fromRaw(category)
    val statusEnum: RequestStatus get() = RequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class CouncilMember(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = CouncilRole.MIEMBRO.name,
    val addedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val roleEnum: CouncilRole get() = CouncilRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Hermandad(
    @DocumentId val id: String = "",
    val name: String = "",
    val titular: String = "",
    val sede: String = "",
    val colorHex: String = "#6E1423",
    val hermanoMayorNombre: String = "",
    val descripcion: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = AnnouncementPriority.NORMAL.name,
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: AnnouncementPriority get() = AnnouncementPriority.fromRaw(priority)
}

object DateUtils {
    private val spanishLocale = Locale("es", "ES")

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun millisToIsoUtc(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(millis))
    }

    fun isoToUtcMillis(iso: String): Long? = try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(iso)?.time
    } catch (_: Exception) {
        null
    }

    fun formatDisplayDate(iso: String): String {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = inFmt.parse(iso) ?: return iso
            val outFmt = SimpleDateFormat("d 'de' MMMM 'de' yyyy", spanishLocale)
            outFmt.format(date)
        } catch (_: Exception) {
            iso
        }
    }

    fun formatShortDayMonth(iso: String): Pair<String, String> {
        return try {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = inFmt.parse(iso) ?: return Pair("--", "---")
            val dayFmt = SimpleDateFormat("dd", Locale.US)
            val monthFmt = SimpleDateFormat("MMM", spanishLocale)
            Pair(dayFmt.format(date), monthFmt.format(date).replace(".", "").uppercase(spanishLocale))
        } catch (_: Exception) {
            Pair("--", "---")
        }
    }

    fun formatMonthYear(year: Int, monthZeroIndexed: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroIndexed)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val fmt = SimpleDateFormat("MMMM yyyy", spanishLocale)
        return fmt.format(cal.time).replaceFirstChar { it.titlecase(spanishLocale) }
    }

    fun formatYearMonthKey(year: Int, monthZeroIndexed: Int): String =
        String.format(Locale.US, "%04d-%02d", year, monthZeroIndexed + 1)

    fun dayIso(year: Int, monthZeroIndexed: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroIndexed + 1, day)

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.length in 5..160 &&
            Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$").matches(trimmed)
    }
}
