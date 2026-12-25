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
    val entries: Map<DiaryCategory, List<String>> = emptyMap()
) {
    operator fun get(category: DiaryCategory): List<String> = entries[category].orEmpty()

    val summaryBadges: List<String>
        get() = this[DiaryCategory.Mood] + this[DiaryCategory.Symptoms] + this[DiaryCategory.Intimacy] +
            listOf(DiaryCategory.Medication, DiaryCategory.Metrics, DiaryCategory.Note)
                .filter { this[it].isNotEmpty() }.map { it.title }

    fun with(category: DiaryCategory, values: List<String>): DayEntry =
        DayEntry(if (values.isEmpty()) entries - category else entries + (category to values))

    fun toggle(category: DiaryCategory, value: String): DayEntry {
        val values = get(category)
        return with(category, if (value in values) values - value else values + value)
    }
}
