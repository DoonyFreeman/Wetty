package app.wetty

import android.app.Application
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
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

class ProfileStore internal constructor(private val app: Application) {
    private companion object {
        const val diaryPrefix = "diary_"
    }

    private val store = PreferenceDataStoreFactory.create {
        app.noBackupFilesDir.resolve("profile.preferences_pb")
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
    private val cycleReminders = stringSetPreferencesKey("cycle_reminders")
    private val endCheckStart = longPreferencesKey("end_check_start")
    private val endCheckAfter = longPreferencesKey("end_check_after")

    private val quickLayoutKey = stringPreferencesKey("quick_layout")
    internal val quickLayout = store.data.map { QuickLayout.decode(it[quickLayoutKey]) }.distinctUntilChanged()

    internal suspend fun saveQuickLayout(layout: QuickLayout) {
        store.edit { prefs ->
            if (prefs[complete] == null) throw IOException("Profile is unavailable")
            prefs[quickLayoutKey] = layout.encode()
        }
    }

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
                calendarForecast = this[calendarForecast] ?: false,
                cycleReminders = CycleReminder.entries.filterTo(mutableSetOf()) { it.id in this[cycleReminders].orEmpty() },
                endCheckStart = this[endCheckStart]?.let(LocalDate::ofEpochDay),
                endCheckAfter = this[endCheckAfter]?.let(LocalDate::ofEpochDay)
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
        this[cycleReminders] = profile.preferences.cycleReminders.mapTo(mutableSetOf()) { it.id }
        remove(endCheckStart)
        remove(endCheckAfter)
        if (profile.preferences.endCheckStart == profile.lastStart && profile.periods.lastOrNull()?.end == null) {
            profile.preferences.endCheckStart?.let { this[endCheckStart] = it.toEpochDay() }
            profile.preferences.endCheckAfter?.let { this[endCheckAfter] = it.toEpochDay() }
        }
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
            for ((date, raw) in prefs.diaryRecords(from, today)) {
                DiaryCodec.measurements(raw).forEach { (kind, value) ->
                    measurements.getOrPut(kind) { mutableListOf() }.add(MeasurementPoint(date, value))
                }
            }
            measurements
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private fun Preferences.readDiaryRange(
        from: LocalDate?,
        today: LocalDate,
        categories: Set<DiaryCategory>
    ): Map<LocalDate, DayEntry> = if (categories.isEmpty()) emptyMap() else
        diaryRecords(from, today).associate { (date, raw) -> date to DiaryCodec.decode(raw, categories) }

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
                val updated = (profile.periods + current.additions).sortedBy { it.start }
                prefs.writePeriods(updated)
                if (updated.lastOrNull()?.start != profile.lastStart || updated.lastOrNull()?.end != null) {
                    prefs.remove(endCheckStart)
                    prefs.remove(endCheckAfter)
                }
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
                put(date, DiaryCodec.decode(entry))
            }
        }
        return WettyBackup(profile, diary, prefs[savedArticles].orEmpty())
    }

    internal suspend fun restore(backup: WettyBackup) {
        store.edit { prefs ->
            val layout = prefs[quickLayoutKey]
            prefs.clear()
            if (layout != null) prefs[quickLayoutKey] = layout
            prefs.writeProfile(backup.profile)
            for ((date, entry) in backup.diary) {
                prefs[diaryKey(date)] = DiaryCodec.encode(entry)
            }
            if (backup.bookmarks.isNotEmpty()) prefs[savedArticles] = backup.bookmarks
        }
    }

    private fun Preferences.readReminderMinute() =
        this[reminderMinute]?.takeIf { it in 0 until 24 * 60 } ?: DEFAULT_REMINDER_MINUTE

    internal suspend fun activeReminderMinute(): Int? = store.data.first().let { prefs ->
        prefs.readReminderMinute().takeIf { prefs[complete] != null && prefs[diaryReminder] == true }
    }

    internal suspend fun reminderProfile(): Profile? = store.data.first().readProfile()

    internal suspend fun claimCycleReminder(
        kind: CycleReminder, due: java.time.ZonedDateTime, now: java.time.ZonedDateTime
    ): Boolean {
        var claimed = false
        store.edit { prefs ->
            val profile = prefs.readProfile() ?: return@edit
            if (!isCycleReminderDue(profile, kind, due, now)) return@edit
            val key = stringPreferencesKey("last_reminder_" + kind.id)
            val claim = cycleReminderKey(profile, kind, due.toLocalDate())
            if (prefs[key] != claim) {
                prefs[key] = claim
                claimed = true
            }
        }
        return claimed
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

    internal fun observeForYou(windows: List<List<LocalDate>>, today: LocalDate) = store.data.map { prefs ->
        val bookmarks = prefs[savedArticles].orEmpty()
        var unavailable = false
        val observation = try {
            val symptoms = buildMap {
                for (date in windows.flatten()) {
                    val raw = prefs[diaryKey(date)] ?: continue
                    put(date, DiaryCodec.decode(raw, setOf(DiaryCategory.Symptoms)).recordedSymptoms)
                }
            }
            findObservation(windows, symptoms)
        } catch (_: IOException) {
            unavailable = true
            null
        }
        val categories = setOf(DiaryCategory.Symptoms, DiaryCategory.Mood)
        val picks = readingPicks(today) { date ->
            try {
                prefs[diaryKey(date)]?.let { DiaryCodec.decode(it, categories) }
            } catch (_: IOException) {
                unavailable = true
                null
            }
        }
        ForYouData(observation, bookmarks, picks, unavailable)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    internal suspend fun toggleArticleSaved(article: Article) {
        store.edit { prefs ->
            if (prefs[complete] == null) throw IOException("Profile is unavailable")
            val previous = prefs[savedArticles].orEmpty()
            val updated = if (article.id in previous) previous - article.id else previous + article.id
            if (updated.isEmpty()) prefs.remove(savedArticles) else prefs[savedArticles] = updated
        }
    }

    internal suspend fun diary(date: LocalDate): DayEntry = observeDiary(date).first()

    internal fun observeDiary(date: LocalDate) = store.data
        .map { it[diaryKey(date)] }
        .distinctUntilChanged()
        .map { raw -> raw?.let { DiaryCodec.decode(it) } ?: DayEntry() }

    internal fun calendarIntimacyDates(month: YearMonth, through: LocalDate) = store.data.map { prefs ->
        val lastDate = minOf(month.atEndOfMonth(), through)
        buildSet {
            if (lastDate < month.atDay(1)) return@buildSet
            for (day in 1..lastDate.dayOfMonth) {
                val date = month.atDay(day)
                val raw = prefs[diaryKey(date)] ?: continue
                if (DiaryCodec.hasIntimacy(raw)) add(date)
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    internal fun calendarDiaryDates(year: Int, through: LocalDate) = store.data.map { prefs ->
        val first = LocalDate.of(year, 1, 1)
        val last = minOf(LocalDate.of(year, 12, 31), through)
        buildSet {
            for (day in first.toEpochDay()..last.toEpochDay()) {
                val date = LocalDate.ofEpochDay(day)
                if (prefs[diaryKey(date)] != null) add(date)
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    internal suspend fun saveDiary(date: LocalDate, entry: DayEntry) = updateDiary(date) { entry }

    internal suspend fun setDiaryMood(date: LocalDate, mood: String?) = updateDiary(date) { raw ->
        (raw?.let { DiaryCodec.decode(it) } ?: DayEntry()).withMood(mood)
    }

    private suspend fun updateDiary(date: LocalDate, update: (String?) -> DayEntry) {
        val key = diaryKey(date)
        val saved = store.edit { prefs ->
            if (prefs[complete] == null) throw IOException("Profile is unavailable")
            if (!date.canRecord()) throw IOException("Diary date is in the future")
            val entry = update(prefs[key])
            if (entry.isEmpty) prefs.remove(key) else prefs[key] = DiaryCodec.encode(entry)
        }
        if (saved[key] != null && date == LocalDate.now()) DiaryReminder.dismiss(app)
    }

    private fun diaryKey(date: LocalDate) = stringPreferencesKey(diaryPrefix + date.toEpochDay())
}

internal data class ForYouData(
    val observation: CycleObservation?,
    val bookmarks: Set<String>,
    val picks: List<ReadingPick>,
    val recordsUnavailable: Boolean
)
