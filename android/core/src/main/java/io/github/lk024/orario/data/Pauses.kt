package io.github.lk024.orario.data

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Una pausa dal [from] al [to] compresi (date ISO), con un nome facoltativo come "Natale". */
@Serializable
data class Pause(val from: String, val to: String, val name: String? = null) {
    val start: LocalDate get() = LocalDate.parse(from)
    val end: LocalDate get() = LocalDate.parse(to)

    operator fun contains(date: LocalDate) = date >= start && date <= end

    companion object {
        fun of(start: LocalDate, end: LocalDate, name: String? = null) =
            Pause(start.toString(), end.toString(), name?.trim()?.ifEmpty { null })
    }
}

/** Primo e ultimo giorno di lezione dell'anno (date ISO): fuori da qui è tutto "Vacanze". */
@Serializable
data class SchoolYear(val start: String, val end: String) {
    val first: LocalDate get() = LocalDate.parse(start)
    val last: LocalDate get() = LocalDate.parse(end)

    companion object {
        fun of(first: LocalDate, last: LocalDate) = SchoolYear(first.toString(), last.toString())
    }
}

/**
 * Le pause e l'anno scolastico, come nella scheda "Pausa" del foglio. Nei giorni in pausa niente
 * promemoria né Live Update, e l'orario si vede attenuato su tutte le app.
 */
@Serializable
data class PauseCalendar(val pauses: List<Pause> = emptyList(), val schoolYear: SchoolYear? = null) {

    /** Cosa scrivere su [date] se non è un giorno di lezione: il nome della pausa, "In pausa" o "Vacanze". */
    fun labelOn(date: LocalDate): String? {
        pauses.firstOrNull { date in it }?.let { return it.name ?: PAUSED }
        val year = schoolYear ?: return null
        return if (date < year.first || date > year.last) HOLIDAYS else null
    }

    fun isPaused(date: LocalDate) = labelOn(date) != null

    /** Le pause non ancora finite, in ordine: quelle passate non servono più nelle impostazioni. */
    fun upcoming(today: LocalDate) = pauses.filter { it.end >= today }.sortedBy { it.from }

    companion object {
        const val PAUSED = "In pausa"
        const val HOLIDAYS = "Vacanze"
    }
}
