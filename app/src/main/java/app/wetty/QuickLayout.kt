package app.wetty

internal enum class QuickItem(val category: DiaryCategory?) {
    Intimacy(DiaryCategory.Intimacy),
    Symptoms(DiaryCategory.Symptoms),
    Mood(DiaryCategory.Mood),
    Discharge(DiaryCategory.Discharge),
    Medication(DiaryCategory.Medication),
    Metrics(DiaryCategory.Metrics),
    Note(DiaryCategory.Note),
    Period(null);

    fun hasRecord(entry: DayEntry, periodRecorded: Boolean): Boolean =
        if (category == null) periodRecorded else entry.hasQuickRecord(category)

    val title get() = category?.title ?: "Месячные"
}

internal data class QuickLayout(
    val order: List<QuickItem> = QuickItem.entries,
    val hidden: Set<QuickItem> = setOf(QuickItem.Medication, QuickItem.Metrics, QuickItem.Note, QuickItem.Period)
) {
    val visible get() = order.filterNot { it in hidden }

    fun toggle(item: QuickItem) = when {
        item in hidden -> copy(hidden = hidden - item)
        visible.size == 1 -> this
        else -> copy(hidden = hidden + item)
    }

    fun move(item: QuickItem, offset: Int): QuickLayout {
        val target = order.indexOf(item) + offset
        if (target !in order.indices) return this
        return copy(order = order.toMutableList().apply { remove(item); add(target, item) })
    }

    fun encode() = order.joinToString(",") { if (it in hidden) "-${it.name}" else it.name }

    companion object {
        fun decode(raw: String?): QuickLayout {
            val tokens = raw?.split(',') ?: return QuickLayout()
            val order = tokens.map { token ->
                QuickItem.entries.find { it.name == token.removePrefix("-") } ?: return QuickLayout()
            }
            if (order.size != QuickItem.entries.size || order.distinct().size != order.size) return QuickLayout()
            val hidden = order.filterIndexed { i, _ -> tokens[i].startsWith("-") }.toSet()
            return if (hidden.size == order.size) QuickLayout() else QuickLayout(order, hidden)
        }
    }
}

internal fun DayEntry.hasQuickRecord(category: DiaryCategory): Boolean = when (category) {
    DiaryCategory.Intimacy -> hasIntimacy
    DiaryCategory.Symptoms -> symptomMarks.isNotEmpty() || this[category].isNotEmpty()
    DiaryCategory.Metrics -> measurements.isNotEmpty() || this[category].isNotEmpty()
    DiaryCategory.Discharge -> !discharge.isEmpty
    else -> this[category].isNotEmpty()
}
