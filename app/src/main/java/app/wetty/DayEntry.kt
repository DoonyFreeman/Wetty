package app.wetty

internal enum class DiaryCategory(val title: String, val icon: Int) {
    Mood("Настроение", R.drawable.quick_mood),
    Symptoms("Симптомы", R.drawable.quick_symptoms),
    Intimacy("Близость", R.drawable.quick_intimacy),
    Medication("Лекарства", R.drawable.quick_medication),
    Metrics("Показатели", R.drawable.quick_metrics),
    Note("Заметка", R.drawable.quick_note)
}

internal data class DayEntry(
    val entries: Map<DiaryCategory, List<String>> = emptyMap(),
    val intimacyEvents: List<IntimacyEvent> = emptyList(),
    val libido: Libido? = null
) {
    operator fun get(category: DiaryCategory): List<String> = entries[category].orEmpty()

    val hasLegacyIntimacy: Boolean
        get() = this[DiaryCategory.Intimacy].isNotEmpty()

    // A legacy checkbox confirms presence on that date with no detail about the event.
    val recordedIntimacy: List<IntimacyEvent>
        get() = if (hasLegacyIntimacy) listOf(IntimacyEvent()) + intimacyEvents else intimacyEvents

    val hasIntimacy: Boolean
        get() = hasLegacyIntimacy || intimacyEvents.isNotEmpty()

    val isEmpty: Boolean
        get() = entries.isEmpty() && intimacyEvents.isEmpty() && libido == null

    fun editIntimacyEvent(index: Int, event: IntimacyEvent?): DayEntry {
        if (hasLegacyIntimacy && index == 0) {
            if (event == IntimacyEvent()) return this
            return copy(
                entries = entries - DiaryCategory.Intimacy,
                intimacyEvents = listOfNotNull(event) + intimacyEvents
            )
        }
        val position = if (hasLegacyIntimacy) index - 1 else index
        return copy(intimacyEvents = intimacyEvents.mapIndexedNotNull { i, previous ->
            if (i == position) event else previous
        })
    }

    val summaryBadges: List<String>
        get() = this[DiaryCategory.Mood] + this[DiaryCategory.Symptoms] +
            listOfNotNull(DiaryCategory.Intimacy.title.takeIf { hasIntimacy }) +
            listOf(DiaryCategory.Medication, DiaryCategory.Metrics, DiaryCategory.Note)
                .filter { this[it].isNotEmpty() }.map { it.title }

    fun with(category: DiaryCategory, values: List<String>): DayEntry =
        copy(entries = if (values.isEmpty()) entries - category else entries + (category to values))

    fun toggle(category: DiaryCategory, value: String): DayEntry {
        val values = get(category)
        return with(category, if (value in values) values - value else values + value)
    }
}
