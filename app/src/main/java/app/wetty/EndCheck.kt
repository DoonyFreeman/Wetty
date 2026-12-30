package app.wetty

import java.time.LocalDate

// This is a question, never a recorded or predicted end. With no history, ask from day two.
internal fun Profile.endCheckDate(): LocalDate? {
    val current = periods.lastOrNull()?.takeIf { it.end == null } ?: return null
    val durations = periods.asReversed().asSequence().mapNotNull { it.bleedingDays }
        .take(6).sorted().toList()
    val days = durations.getOrNull(durations.size / 2) ?: 2L
    val usual = current.start.plusDays((days - 1).coerceIn(1, 13))
    val deferred = preferences.endCheckAfter?.takeIf { preferences.endCheckStart == current.start }
    return maxOf(usual, deferred ?: usual)
}

internal fun Profile.shouldAskForEnd(today: LocalDate): Boolean {
    val due = endCheckDate() ?: return false
    return today in due..maxOf(due, periods.last().start.plusDays(13))
}
