package app.wetty

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Profile(
    val name: String?,
    val periods: List<Period>,
    val preferences: WettyPreferences = WettyPreferences()
) {
    val lastStart: LocalDate? get() = periods.lastOrNull()?.start

    fun dayOn(date: LocalDate): Long? = periods.lastOrNull { it.start <= date }?.start?.let {
        ChronoUnit.DAYS.between(it, date) + 1
    }
}

fun profileFrom(rawName: String, start: LocalDate?, today: LocalDate): Profile? {
    if (start != null && start > today) return null
    return Profile(rawName.trim().ifEmpty { null }, listOfNotNull(start?.let(::Period)))
}
