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
    data class QuickDraft(val date: LocalDate, val category: DiaryCategory, val entry: DayEntry)

    var quickDraft by mutableStateOf<QuickDraft?>(null)
        private set

    fun beginQuick(date: LocalDate, category: DiaryCategory, entry: DayEntry) {
        if (quickDraft != null || saving || pending != null) return
        quickDraft = QuickDraft(date, category, entry)
        when (category) {
            DiaryCategory.Discharge -> dischargeEditor = DischargeEditor(date, entry.discharge)
            DiaryCategory.Note -> editor = Editor(date, category, entry[category].firstOrNull().orEmpty())
            DiaryCategory.Medication -> if (entry[category].isEmpty()) editor = Editor(date, category, "")
            else -> Unit
        }
    }

    fun changeQuick(entry: DayEntry) {
        if (!saving && pending == null) quickDraft = quickDraft?.copy(entry = entry)
    }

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
