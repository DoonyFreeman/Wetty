package app.wetty

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class ProfileStore(context: Context) {
    private val store = PreferenceDataStoreFactory.create {
        context.noBackupFilesDir.resolve("profile.preferences_pb")
    }
    private val name = stringPreferencesKey("name")
    private val start = longPreferencesKey("start")
    private val complete = stringPreferencesKey("complete")

    val profile = store.data.map { prefs ->
        if (prefs[complete] == null) null else Profile(
            prefs[name], prefs[start]?.let(LocalDate::ofEpochDay)
        )
    }

    suspend fun save(profile: Profile?) {
        store.edit { prefs ->
            prefs.clear()
            if (profile != null) {
                prefs[complete] = "yes"
                profile.name?.let { prefs[name] = it }
                profile.lastStart?.let { prefs[start] = it.toEpochDay() }
            }
        }
    }
}
