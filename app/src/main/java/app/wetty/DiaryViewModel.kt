package app.wetty

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate

internal class DiaryViewModel : ViewModel() {
    data class Editor(val date: LocalDate, val category: DiaryCategory, val text: String)
    data class IntimacyEditor(val date: LocalDate, val index: Int?, val event: IntimacyEvent)
    data class SymptomEditor(val date: LocalDate, val symptom: DiarySymptom? = null, val mark: SymptomMark? = null)
    data class DischargeEditor(val date: LocalDate, val draft: Discharge)
    data class MeasurementEditor(val date: LocalDate, val kind: MeasurementKind, val text: String)
    data class Edit(val date: LocalDate, val entry: DayEntry)

    // Keep unsaved health data in memory across rotation, never in the saved-state bundle.
    data class QuickDraft(
        val date: LocalDate,
        val category: DiaryCategory,
        val entry: DayEntry,
        val text: String = if (category == DiaryCategory.Note) entry[category].firstOrNull().orEmpty() else "",
        val inputs: Map<MeasurementKind, String> = emptyMap(),
        val symptom: DiarySymptom? = null
    ) {
        // Keep partial decimal input intact. An invalid field must block the whole save.
        fun result(): DayEntry? {
            if (category == DiaryCategory.Symptoms) {
                return if (text.isBlank()) entry else entry.withCustomSymptom(text)
            }
            if (category == DiaryCategory.Note) {
                return entry.with(category, listOfNotNull(text.trim().ifEmpty { null }))
            }
            if (category != DiaryCategory.Metrics && category != DiaryCategory.Medication) return entry
            var next = entry
            for ((kind, input) in inputs) {
                val value = if (input.isEmpty()) null else Measurement.parse(input) ?: return null
                next = next.withMeasurement(kind, value)
            }
            if (text.isBlank()) return next
            if (entry[category].size >= 24) return null
            return next.with(category, entry[category] + text.trim())
        }
    }

    class QuickPeriod(val original: Period?, start: LocalDate) {
        var period by mutableStateOf(original ?: Period(start))
    }

    var quickPeriod by mutableStateOf<QuickPeriod?>(null)
        private set

    var configuring by mutableStateOf(false)
        private set
    var layoutFailed by mutableStateOf(false)
        private set

    fun configureQuick(open: Boolean) {
        if (quickDraft != null || quickPeriod != null || saving || pending != null) return
        configuring = open
        layoutFailed = false
    }

    fun saveQuickLayout(store: ProfileStore, layout: QuickLayout) {
        if (!configuring || saving) return
        saving = true
        layoutFailed = false
        viewModelScope.launch {
            try {
                store.saveQuickLayout(layout)
                configuring = false
            } catch (_: IOException) {
                layoutFailed = true
            } finally {
                saving = false
            }
        }
    }

    fun beginQuickPeriod(date: LocalDate, periods: List<Period>) {
        if (configuring || quickDraft != null || quickPeriod != null || saving || pending != null) return
        val start = periods.periodEditorDate(date)
        quickPeriod = QuickPeriod(periods.firstOrNull { it.start == start }, start)
    }

    var quickDraft by mutableStateOf<QuickDraft?>(null)
        private set

    fun beginQuick(date: LocalDate, category: DiaryCategory, entry: DayEntry) {
        if (configuring || quickDraft != null || quickPeriod != null || saving || pending != null) return
        quickDraft = QuickDraft(date, category, entry)
    }

    fun updateQuick(transform: (QuickDraft) -> QuickDraft) {
        if (!saving && pending == null && written == null) quickDraft = quickDraft?.let(transform)
    }

    fun changeQuick(entry: DayEntry) = updateQuick { it.copy(entry = entry) }

    fun changeQuickEvent(index: Int, event: IntimacyEvent?) {
        val draft = quickDraft?.takeIf { it.category == DiaryCategory.Intimacy } ?: return
        val day = draft.entry
        val count = day.recordedIntimacy.size
        when {
            index in 0 until count -> changeQuick(day.editIntimacyEvent(index, event))
            index == count && count < MAX_INTIMACY_EVENTS_PER_DAY && event != null ->
                changeQuick(day.copy(intimacyEvents = day.intimacyEvents + event))
        }
    }

    var editor by mutableStateOf<Editor?>(null)
    var intimacyEditor by mutableStateOf<IntimacyEditor?>(null)
    var symptomEditor by mutableStateOf<SymptomEditor?>(null)
    var dischargeEditor by mutableStateOf<DischargeEditor?>(null)
    var measurementEditor by mutableStateOf<MeasurementEditor?>(null)
    var pending by mutableStateOf<Edit?>(null)
        private set
    var written by mutableStateOf<Edit?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var moodErrorDay by mutableStateOf<LocalDate?>(null)
        private set

    fun cancelPending() {
        if (!saving) pending = null
    }

    fun acknowledge(edit: Edit) {
        if (written === edit) written = null
    }

    fun dismissEditors() {
        configuring = false
        layoutFailed = false
        quickPeriod = null
        quickDraft = null
        editor = null
        intimacyEditor = null
        symptomEditor = null
        dischargeEditor = null
        measurementEditor = null
    }

    fun clear() {
        dismissEditors()
        pending = null
        written = null
        moodErrorDay = null
    }

    fun save(store: ProfileStore, date: LocalDate, entry: DayEntry) {
        if (saving) return
        val edit = Edit(date, entry)
        pending = edit
        saving = true
        viewModelScope.launch {
            try {
                store.saveDiary(date, entry)
                written = edit
                pending = null
            } catch (_: IOException) {
                // The user can retry or discard the draft.
            } finally {
                saving = false
            }
        }
    }

    fun setMood(store: ProfileStore, date: LocalDate, mood: String?) {
        if (saving || pending != null) return
        moodErrorDay = null
        saving = true
        viewModelScope.launch {
            try {
                store.setDiaryMood(date, mood)
            } catch (_: IOException) {
                moodErrorDay = date
            } finally {
                saving = false
            }
        }
    }
}
