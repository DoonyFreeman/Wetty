package app.wetty

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate

class ProfileStore(context: Context) {
    private val store = PreferenceDataStoreFactory.create {
        context.noBackupFilesDir.resolve("profile.preferences_pb")
    }
    private val name = stringPreferencesKey("name")
    private val start = longPreferencesKey("start")
    private val complete = stringPreferencesKey("complete")

    private val periods = stringSetPreferencesKey("periods")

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
        return Profile(this[name], history)
    }

    suspend fun update(transform: (Profile?) -> Profile?): Profile? = store.edit { prefs ->
        val profile = transform(prefs.readProfile())
        if (profile == null) {
            prefs.clear()
        } else {
            prefs.remove(name)
            prefs.remove(start)
            prefs[complete] = "yes"
            profile.name?.let { prefs[name] = it }
            prefs[periods] = profile.periods.mapTo(mutableSetOf()) { period ->
                val first = period.start.toEpochDay().toString()
                period.end?.let { first + ":" + it.toEpochDay() } ?: first
            }
        }
    }.readProfile()

    internal suspend fun diary(date: LocalDate): DayEntry {
        val raw = store.data.first()[diaryKey(date)] ?: return DayEntry()
        return try {
            val json = JSONObject(raw)
            DayEntry(buildMap {
                for (category in DiaryCategory.entries) {
                    if (!json.has(category.name)) continue
                    val values = json.getJSONArray(category.name)
                    put(category, List(values.length()) { values.getString(it) })
                }
            })
        } catch (_: JSONException) {
            throw IOException("Could not read the diary entry")
        }
    }

    internal suspend fun saveDiary(date: LocalDate, entry: DayEntry) {
        val key = diaryKey(date)
        val json = JSONObject()
        entry.entries.forEach { (category, values) -> json.put(category.name, JSONArray(values)) }
        store.edit { prefs ->
            if (prefs[complete] == null) throw IOException("Profile is unavailable")
            if (entry.entries.isEmpty()) prefs.remove(key) else prefs[key] = json.toString()
        }
    }

    private fun diaryKey(date: LocalDate) = stringPreferencesKey("diary_" + date.toEpochDay())

}
