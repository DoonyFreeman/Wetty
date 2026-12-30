package app.wetty

import java.io.Serializable
import java.time.LocalDate

// Null follows midnight. A forecast preview must never replace a writable date.
internal data class MainDates(
    private val pinned: LocalDate? = null,
    val calendarPreview: LocalDate? = null
) : Serializable {
    fun selected(today: LocalDate) = pinned?.coerceAtMost(today) ?: today

    fun select(date: LocalDate, today: LocalDate) =
        MainDates(pinned = date.takeIf { it < today })

    fun openCalendar(date: LocalDate, today: LocalDate) =
        if (date > today) copy(calendarPreview = date) else select(date, today)
}

internal data class PeriodRoute(val date: LocalDate, val adding: Boolean, val chooseEnd: Boolean = false, val suggestedEnd: LocalDate? = null) : Serializable
