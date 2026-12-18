package app.wetty

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Profile(val name: String?, val lastStart: LocalDate?) {
    fun dayOn(date: LocalDate): Long? = lastStart?.takeUnless { it > date }?.let {
        ChronoUnit.DAYS.between(it, date) + 1
    }
}

fun profileFrom(rawName: String, start: LocalDate?, today: LocalDate): Profile? {
    if (start != null && start > today) return null
    return Profile(rawName.trim().ifEmpty { null }, start)
}
