package app.wetty

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

class ProfileStore(context: Context) {
    companion object {
        private const val diaryPrefix = "diary_"
        private var shared: ProfileStore? = null

        @Synchronized
        internal fun get(context: Context): ProfileStore =
            shared ?: ProfileStore(context.applicationContext).also { shared = it }
    }

    private val app = context.applicationContext
    private val store = PreferenceDataStoreFactory.create {
        context.noBackupFilesDir.resolve("profile.preferences_pb")
    }
    private val name = stringPreferencesKey("name")
    private val start = longPreferencesKey("start")
    private val complete = stringPreferencesKey("complete")

    private val periods = stringSetPreferencesKey("periods")
    private val savedArticles = stringSetPreferencesKey("saved_articles")
    private val palette = stringPreferencesKey("palette")
    private val animateWetty = booleanPreferencesKey("animate_wetty")
    private val hideRecentPreview = booleanPreferencesKey("hide_recent_preview")

    private val calendarForecast = booleanPreferencesKey("calendar_forecast")
    private val diaryReminder = booleanPreferencesKey("diary_reminder")
    private val reminderMinute = intPreferencesKey("reminder_minute")
    private val lastReminderDay = longPreferencesKey("last_reminder_day")

    val profile = store.data.map { it.readProfile() }

    private fun Preferences.readProfile(): Profile? {
        if (this[complete] == null) return null
        val history = this[periods]?.map { value ->
            val start = LocalDate.ofEpochDay(value.substringBefore(':').toLong())
            val end = value.substringAfter(':', "").takeIf { it.isNotEmpty() }?.let {
                LocalDate.ofEpochDay(it.toLong())
            }
            Period(start, end)
        }?.sortedBy { it.start } ?: listOfNotNull(this[start]?.let { Period(LocalDate.ofEpochDay(it)) })
        return Profile(
            this[name], history,
            WettyPreferences(
                palette = WettyPalette.entries.firstOrNull { it.name == this[palette] } ?: WettyPalette.Rose,
                animateWetty = this[animateWetty] ?: true,
                hideRecentPreview = this[hideRecentPreview] ?: false,
                diaryReminder = this[diaryReminder] ?: false,
                reminderMinute = readReminderMinute(),
                calendarForecast = this[calendarForecast] ?: false
            )
        )
    }

    suspend fun update(transform: (Profile?) -> Profile?): Profile? = store.edit { prefs ->
        val profile = transform(prefs.readProfile())
        if (profile == null) {
            prefs.clear()
        } else {
            prefs.writeProfile(profile)
        }
    }.readProfile()

    private fun MutablePreferences.writeProfile(profile: Profile) {
        remove(name)
        remove(start)
        this[complete] = "yes"
        profile.name?.let { this[name] = it }
        this[palette] = profile.preferences.palette.name
        this[animateWetty] = profile.preferences.animateWetty
        this[hideRecentPreview] = profile.preferences.hideRecentPreview
        this[calendarForecast] = profile.preferences.calendarForecast
        this[diaryReminder] = profile.preferences.diaryReminder
        this[reminderMinute] = profile.preferences.reminderMinute
        writePeriods(profile.periods)
    }

    private fun MutablePreferences.writePeriods(history: List<Period>) {
        this[periods] = history.mapTo(mutableSetOf()) { period ->
            val first = period.start.toEpochDay().toString()
            period.end?.let { first + ":" + it.toEpochDay() } ?: first
        }
    }

    internal suspend fun cycleReport(
        range: AnalyticsRange,
        today: LocalDate,
        sections: Set<ReportSection>
    ): CycleReport {
        val prefs = store.data.first()
        val profile = prefs.readProfile() ?: throw IOException("Profile is unavailable")
        val categories = sections.flatMap { it.categories }.toSet()
        val from = range.months?.let(today::minusMonths)
        val diary = prefs.readDiaryRange(from, today, categories)
        return CycleReport.build(range, today, sections, profile.periods, diary)
    }

    internal fun observeSymptomAnalytics(range: AnalyticsRange, today: LocalDate) = store.data
        .map { prefs ->
            val from = range.months?.let(today::minusMonths)
            val days = prefs.readDiaryRange(from, today, setOf(DiaryCategory.Symptoms))
            val stats = symptomStatistics(days, today, range)
            val windows = prefs.readProfile()?.periods.orEmpty().observationWindows(today, from)
            SymptomAnalytics(stats, windows.size, findObservations(windows, stats.marksByDate))
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    internal fun observeMeasurements(range: AnalyticsRange, today: LocalDate) = store.data
        .map { prefs ->
            val from = range.months?.let(today::minusMonths)
            val measurements = mutableMapOf<MeasurementKind, MutableList<MeasurementPoint>>()
            try {
                for ((date, raw) in prefs.diaryRecords(from, today)) {
                    JSONObject(raw).readMeasurements().forEach { (kind, value) ->
                        measurements.getOrPut(kind) { mutableListOf() }.add(MeasurementPoint(date, value))
                    }
                }
            } catch (_: JSONException) {
                throw IOException("Could not read the diary measurements")
            }
            measurements
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private fun Preferences.readDiaryRange(
        from: LocalDate?,
        today: LocalDate,
        categories: Set<DiaryCategory>
    ): Map<LocalDate, DayEntry> = if (categories.isEmpty()) emptyMap() else
        diaryRecords(from, today).associate { (date, raw) -> date to readDiary(raw, categories) }

    private fun Preferences.diaryRecords(from: LocalDate?, through: LocalDate) = sequence {
        val firstDay = from?.toEpochDay() ?: LocalDate.MIN.toEpochDay()
        val lastDay = through.toEpochDay()
        for ((key, raw) in asMap()) {
            if (!key.name.startsWith(diaryPrefix)) continue
            val epoch = key.name.removePrefix(diaryPrefix).toLongOrNull() ?: continue
            if (epoch !in firstDay..lastDay) continue
            val entry = raw as? String ?: throw IOException("Could not read the diary entry")
            yield(LocalDate.ofEpochDay(epoch) to entry)
        }
    }

    internal suspend fun importFlo(export: FloExport, approved: FloPreview): FloPreview {
        var current = approved
        store.edit { prefs ->
            val profile = prefs.readProfile() ?: throw IOException("Profile is unavailable")
            current = export.preview(profile.periods, LocalDate.now())
            if (current == approved && current.additions.isNotEmpty()) {
                prefs.remove(start)
                prefs.writePeriods(profile.periods + current.additions)
            }
        }
        return current
    }

    internal suspend fun backup(): WettyBackup {
        val prefs = store.data.first()
        val profile = prefs.readProfile() ?: throw IOException("Profile is unavailable")
        val diary = buildMap {
            for ((key, raw) in prefs.asMap()) {
                if (!key.name.startsWith(diaryPrefix)) continue
                val day = key.name.removePrefix(diaryPrefix).toLongOrNull() ?: continue
                val date = LocalDate.ofEpochDay(day)
                val entry = raw as? String ?: throw IOException("Could not read the diary entry")
                put(date, readDiary(entry))
            }
        }
        return WettyBackup(profile, diary, prefs[savedArticles].orEmpty())
    }

    internal suspend fun restore(backup: WettyBackup) {
        store.edit { prefs ->
            prefs.clear()
            prefs.writeProfile(backup.profile)
            for ((date, entry) in backup.diary) {
                prefs[diaryKey(date)] = encodeDiary(entry)
            }
            if (backup.bookmarks.isNotEmpty()) prefs[savedArticles] = backup.bookmarks
        }
    }

    private fun Preferences.readReminderMinute() =
        this[reminderMinute]?.takeIf { it in 0 until 24 * 60 } ?: DEFAULT_REMINDER_MINUTE

    internal suspend fun activeReminderMinute(): Int? = store.data.first().let { prefs ->
        prefs.readReminderMinute().takeIf { prefs[complete] != null && prefs[diaryReminder] == true }
    }

    internal suspend fun claimDiaryReminder(date: LocalDate, minute: Int): Boolean {
        var claimed = false
        store.edit { prefs ->
            val day = date.toEpochDay()
            if (prefs[complete] != null && prefs[diaryReminder] == true && prefs.readReminderMinute() == minute &&
                prefs[diaryKey(date)] == null && (prefs[lastReminderDay] ?: Long.MIN_VALUE) < day
            ) {
                prefs[lastReminderDay] = day
                claimed = true
            }
        }
        return claimed
    }

    internal suspend fun forYouData(windows: List<List<LocalDate>>): ForYouData {
        val prefs = store.data.first()
        val bookmarks = prefs[savedArticles].orEmpty()
        return try {
            val symptoms = buildMap {
                for (date in windows.flatten()) {
                    val raw = prefs[diaryKey(date)] ?: continue
                    put(date, readDiary(raw, setOf(DiaryCategory.Symptoms)).recordedSymptoms)
                }
            }
            ForYouData(findObservation(windows, symptoms), bookmarks)
        } catch (_: IOException) {
            ForYouData(null, bookmarks, observationUnavailable = true)
        }
    }

    internal suspend fun setArticleSaved(article: Article, saved: Boolean): Set<String> = store.edit { prefs ->
        if (prefs[complete] == null) throw IOException("Profile is unavailable")
        val previous = prefs[savedArticles].orEmpty()
        val updated = if (saved) previous + article.id else previous - article.id
        if (updated.isEmpty()) prefs.remove(savedArticles) else prefs[savedArticles] = updated
    }[savedArticles].orEmpty()

    internal suspend fun diary(date: LocalDate): DayEntry = observeDiary(date).first()

    internal fun observeDiary(date: LocalDate) = store.data
        .map { it[diaryKey(date)] }
        .distinctUntilChanged()
        .map { raw -> raw?.let { readDiary(it) } ?: DayEntry() }

    private fun readDiary(raw: String, categories: Iterable<DiaryCategory> = DiaryCategory.entries): DayEntry =
        try {
            val json = JSONObject(raw)
            val marks = buildMap {
                for (category in categories) {
                    if (category == DiaryCategory.Discharge || !json.has(category.name)) continue
                    put(category, json.readMarks(category))
                }
            }
            val includeIntimacy = DiaryCategory.Intimacy in categories
            val events = if (includeIntimacy) json.readIntimacyEvents() else emptyList()
            if (events.size == MAX_INTIMACY_EVENTS_PER_DAY && DiaryCategory.Intimacy in marks) {
                throw JSONException("Too many intimacy events")
            }
            val libido = if (includeIntimacy && json.has("libido")) {
                val id = json.getString("libido")
                Libido.entries.firstOrNull { it.id == id } ?: throw JSONException("Unknown libido")
            } else null
            val symptoms = if (DiaryCategory.Symptoms in categories) json.readSymptomMarks() else emptyMap()
            val discharge = if (DiaryCategory.Discharge in categories && json.has("discharge")) {
                val record = json.getJSONObject("discharge")
                Discharge.fromIds(
                    record.optString("texture"), record.optString("color"), record.optString("amount")
                ) ?: throw JSONException("Unknown discharge mark")
            } else Discharge()
            val measurements = if (DiaryCategory.Metrics in categories) json.readMeasurements() else emptyMap()
            DayEntry(marks, events, libido, symptoms, discharge, measurements)
        } catch (_: JSONException) {
            throw IOException("Could not read the diary entry")
        }

    internal suspend fun calendarIntimacyDates(month: YearMonth, through: LocalDate): Set<LocalDate> {
        val lastDate = minOf(month.atEndOfMonth(), through)
        if (lastDate < month.atDay(1)) return emptySet()
        val prefs = store.data.first()
        return try {
            buildSet {
                for (day in 1..lastDate.dayOfMonth) {
                    val date = month.atDay(day)
                    val raw = prefs[diaryKey(date)] ?: continue
                    val json = JSONObject(raw)
                    if (json.readMarks(DiaryCategory.Intimacy).isNotEmpty() ||
                        json.optJSONArray("intimacy_events")?.length()?.let { it > 0 } == true
                    ) add(date)
                }
            }
        } catch (_: JSONException) {
            throw IOException("Could not read the calendar marks")
        }
    }

    internal suspend fun calendarDiaryDates(year: Int, through: LocalDate): Set<LocalDate> {
        val first = LocalDate.of(year, 1, 1)
        val last = minOf(LocalDate.of(year, 12, 31), through)
        val prefs = store.data.first()
        return buildSet {
            for (day in first.toEpochDay()..last.toEpochDay()) {
                val date = LocalDate.ofEpochDay(day)
                if (prefs[diaryKey(date)] != null) add(date)
            }
        }
    }

    internal suspend fun saveDiary(date: LocalDate, entry: DayEntry) = updateDiary(date) { entry }

    internal suspend fun setDiaryMood(date: LocalDate, mood: String?) = updateDiary(date) { raw ->
        (raw?.let { readDiary(it) } ?: DayEntry()).withMood(mood)
    }

    private suspend fun updateDiary(date: LocalDate, update: (String?) -> DayEntry) {
        val key = diaryKey(date)
        val saved = store.edit { prefs ->
            if (prefs[complete] == null) throw IOException("Profile is unavailable")
            if (!date.canRecord()) throw IOException("Diary date is in the future")
            val entry = update(prefs[key])
            if (entry.isEmpty) prefs.remove(key) else prefs[key] = encodeDiary(entry)
        }
        if (saved[key] != null && date == LocalDate.now()) DiaryReminder.dismiss(app)
    }

    private fun encodeDiary(entry: DayEntry): String {
        val json = JSONObject()
        entry.entries.forEach { (category, values) -> json.put(category.name, JSONArray(values)) }
        if (entry.intimacyEvents.isNotEmpty()) {
            json.put("intimacy_events", JSONArray().apply {
                entry.intimacyEvents.forEach { event ->
                    put(JSONObject().put("condom", event.condom.id)
                        .put("methods", JSONArray(event.contraception.map { it.id })))
                }
            })
        }
        entry.libido?.let { json.put("libido", it.id) }
        if (entry.symptomMarks.isNotEmpty()) {
            json.put("symptom_marks", JSONObject().apply {
                entry.symptomMarks.forEach { (symptom, mark) -> put(symptom.id, mark.id) }
            })
        }
        if (!entry.discharge.isEmpty) {
            json.put("discharge", JSONObject().apply {
                entry.discharge.texture?.let { put("texture", it.id) }
                entry.discharge.color?.let { put("color", it.id) }
                entry.discharge.amount?.let { put("amount", it.id) }
            })
        }
        if (entry.measurements.isNotEmpty()) {
            json.put("measurements", JSONObject().apply {
                entry.measurements.forEach { (kind, value) -> put(kind.id, value.decimal) }
            })
        }
        return json.toString()
    }

    private fun JSONObject.readMeasurements(): Map<MeasurementKind, Measurement> {
        if (!has("measurements")) return emptyMap()
        val values = getJSONObject("measurements")
        return buildMap {
            for (id in values.keys()) {
                val kind = MeasurementKind.entries.firstOrNull { it.id == id } ?: throw JSONException("Unknown measurement")
                val value = (values.get(id) as? String)?.let(Measurement::parse)
                    ?: throw JSONException("Invalid measurement value")
                put(kind, value)
            }
        }
    }

    private fun JSONObject.readSymptomMarks(): Map<DiarySymptom, SymptomMark> {
        if (!has("symptom_marks")) return emptyMap()
        val marks = getJSONObject("symptom_marks")
        return buildMap {
            for (id in marks.keys()) {
                val symptom = DiarySymptom.entries.firstOrNull { it.id == id } ?: throw JSONException("Unknown symptom")
                val status = marks.getString(id)
                val mark = SymptomMark.entries.firstOrNull { it.id == status } ?: throw JSONException("Unknown symptom mark")
                put(symptom, mark)
            }
        }
    }

    private fun JSONObject.readIntimacyEvents(): List<IntimacyEvent> {
        if (!has("intimacy_events")) return emptyList()
        val events = getJSONArray("intimacy_events")
        if (events.length() > MAX_INTIMACY_EVENTS_PER_DAY) throw JSONException("Too many intimacy events")
        return List(events.length()) { index ->
            val event = events.getJSONObject(index)
            val methods = event.getJSONArray("methods")
            if (methods.length() > Contraception.entries.size) throw JSONException("Too many methods")
            IntimacyEvent.fromIds(event.getString("condom"), List(methods.length()) { methods.getString(it) })
                ?: throw JSONException("Invalid intimacy event")
        }
    }

    private fun diaryKey(date: LocalDate) = stringPreferencesKey(diaryPrefix + date.toEpochDay())

    private fun JSONObject.readMarks(category: DiaryCategory): List<String> {
        if (!has(category.name)) return emptyList()
        val values = getJSONArray(category.name)
        return List(values.length()) { values.getString(it) }
    }
}

internal data class ForYouData(
    val observation: CycleObservation?,
    val bookmarks: Set<String>,
    val observationUnavailable: Boolean = false
)
