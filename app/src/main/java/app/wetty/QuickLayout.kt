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

    val title get() = category?.title ?: "Месячные"
}

internal data class QuickLayout(
    val order: List<QuickItem> = QuickItem.entries,
    val hidden: Set<QuickItem> = setOf(QuickItem.Medication, QuickItem.Metrics, QuickItem.Note, QuickItem.Period),
    val favorites: List<DiarySymptom> = emptyList()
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

    fun pin(item: DiarySymptom) = copy(
        favorites = if (item in favorites) favorites - item else favorites + item
    )

    fun choices(marked: Set<DiarySymptom>, expanded: Boolean): List<DiarySymptom> =
        if (favorites.isEmpty()) DiarySymptom.entries
        else favorites + DiarySymptom.entries.filter { it !in favorites && (expanded || it in marked) }

    fun encode() = order.joinToString(",") { if (it in hidden) "-${it.name}" else it.name } +
        if (favorites.isEmpty()) "" else favorites.joinToString(",", prefix = "|") { it.id }

    companion object {
        fun decode(raw: String?): QuickLayout {
            val tokens = raw?.substringBefore('|')?.split(',') ?: return QuickLayout()
            val order = tokens.map { token ->
                QuickItem.entries.find { it.name == token.removePrefix("-") } ?: return QuickLayout()
            }
            if (order.size != QuickItem.entries.size || order.distinct().size != order.size) return QuickLayout()
            val hidden = order.filterIndexed { i, _ -> tokens[i].startsWith("-") }.toSet()
            if (hidden.size == order.size) return QuickLayout()
            val favorites = raw.substringAfter('|', "").split(',').mapNotNull { id ->
                DiarySymptom.entries.find { it.id == id }
            }.distinct()
            return QuickLayout(order, hidden, favorites)
        }
    }
}
