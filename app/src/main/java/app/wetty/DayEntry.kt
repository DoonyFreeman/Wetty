package app.wetty

internal enum class DiaryCategory(val title: String, val icon: Int) {
    Mood("Настроение", R.drawable.quick_mood),
    Symptoms("Симптомы", R.drawable.quick_symptoms),
    Intimacy("Близость", R.drawable.quick_intimacy),
    Medication("Лекарства", R.drawable.quick_medication),
    Metrics("Показатели", R.drawable.quick_metrics),
    Discharge("Выделения", R.drawable.quick_period),
    Note("Заметка", R.drawable.quick_note)
}

internal data class DayEntry(
    val entries: Map<DiaryCategory, List<String>> = emptyMap(),
    val intimacyEvents: List<IntimacyEvent> = emptyList(),
    val libido: Libido? = null,
    val symptomMarks: Map<DiarySymptom, SymptomMark> = emptyMap(),
    val discharge: Discharge = Discharge(),
    val measurements: Map<MeasurementKind, Measurement> = emptyMap()
) {
    operator fun get(category: DiaryCategory): List<String> = entries[category].orEmpty()

    val hasLegacyIntimacy: Boolean
        get() = this[DiaryCategory.Intimacy].isNotEmpty()

    // A legacy checkbox confirms presence on that date with no detail about the event.
    val recordedIntimacy: List<IntimacyEvent>
        get() = if (hasLegacyIntimacy) listOf(IntimacyEvent()) + intimacyEvents else intimacyEvents

    val hasIntimacy: Boolean
        get() = hasLegacyIntimacy || intimacyEvents.isNotEmpty()

    val canToggleIntimacy: Boolean
        get() = !hasLegacyIntimacy && (!hasIntimacy || intimacyEvents.singleOrNull() == IntimacyEvent())

    fun toggleSimpleIntimacy(): DayEntry = when {
        !canToggleIntimacy -> this
        hasIntimacy -> copy(intimacyEvents = emptyList())
        else -> copy(intimacyEvents = listOf(IntimacyEvent()))
    }

    val recordedSymptoms: Map<DiarySymptom, SymptomMark>
        get() {
            val legacy = this[DiaryCategory.Symptoms]
            return buildMap {
                for (symptom in DiarySymptom.entries) {
                    val mark = symptomMarks[symptom] ?: SymptomMark.Present.takeIf { symptom.title in legacy }
                    if (mark != null) put(symptom, mark)
                }
            }
        }

    val presentSymptoms: Set<DiarySymptom>
        get() = recordedSymptoms.filterValues { it.isPresent }.keys

    val unrecognizedSymptoms: List<String>
        get() = this[DiaryCategory.Symptoms].filter { label -> DiarySymptom.entries.none { it.title == label } }

    fun withCustomSymptom(input: String): DayEntry? {
        val label = input.symptomLabel()
        if (label.isBlank() || label.length > 60 || label.any { it.isISOControl() || it.category == CharCategory.FORMAT }) return null
        if (DiarySymptom.entries.any { it.title.equals(label, ignoreCase = true) }) return null
        val custom = unrecognizedSymptoms
        if (custom.size >= 24 || custom.any { it.symptomLabel().equals(label, ignoreCase = true) }) return null
        return with(DiaryCategory.Symptoms, this[DiaryCategory.Symptoms] + label)
    }

    fun withoutCustomSymptom(index: Int): DayEntry {
        var current = 0
        return with(DiaryCategory.Symptoms, this[DiaryCategory.Symptoms].filterNot { label ->
            DiarySymptom.entries.none { it.title == label } && current++ == index
        })
    }

    fun withSymptom(symptom: DiarySymptom, mark: SymptomMark?): DayEntry =
        with(DiaryCategory.Symptoms, this[DiaryCategory.Symptoms].filterNot { it == symptom.title })
            .copy(symptomMarks = if (mark == null) symptomMarks - symptom else symptomMarks + (symptom to mark))

    val isEmpty: Boolean
        get() = entries.isEmpty() && intimacyEvents.isEmpty() && libido == null && symptomMarks.isEmpty() &&
            discharge.isEmpty && measurements.isEmpty()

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
        get() = this[DiaryCategory.Mood] + presentSymptoms.map { it.title } + unrecognizedSymptoms +
            listOfNotNull(
                DiaryCategory.Intimacy.title.takeIf { hasIntimacy },
                DiaryCategory.Discharge.title.takeUnless { discharge.isEmpty }
            ) +
            listOf(DiaryCategory.Medication, DiaryCategory.Metrics, DiaryCategory.Note)
                .filter { this[it].isNotEmpty() || (it == DiaryCategory.Metrics && measurements.isNotEmpty()) }.map { it.title }

    fun withMeasurement(kind: MeasurementKind, value: Measurement?): DayEntry =
        copy(measurements = if (value == null) measurements - kind else measurements + (kind to value))

    fun with(category: DiaryCategory, values: List<String>): DayEntry =
        copy(entries = if (values.isEmpty()) entries - category else entries + (category to values))

    fun withMood(mood: String?): DayEntry = with(DiaryCategory.Mood, listOfNotNull(mood))
}

private val symptomWhitespace = Regex("[\\s\\p{Z}]+")
private fun String.symptomLabel() = trim().replace(symptomWhitespace, " ")
