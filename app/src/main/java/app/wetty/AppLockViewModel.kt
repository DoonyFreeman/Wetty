package app.wetty

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

internal class AppLockViewModel(application: Application) : AndroidViewModel(application) {
    // Android backup is disabled. This device setting stays outside the portable diary archive.
    // Neither biometrics nor the phone's credential enter Wetty storage.
    private val preferences = application.getSharedPreferences("wetty_lock", Context.MODE_PRIVATE)
    var state by mutableStateOf(AppLockState(preferences.getBoolean("enabled", false)))
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun request(purpose: AppLockPurpose): Long? {
        if (state.pending != null) return null
        message = null
        state = state.request(purpose)
        return state.generation
    }

    fun finish(id: Long, success: Boolean, error: String? = null) {
        val next = state.finish(id, success)
        if (next == state) return
        if (next.enabled != state.enabled) {
            val edit = preferences.edit().putBoolean("enabled", next.enabled)
            if (!next.enabled) edit.remove("grace")
            if (!edit.commit()) {
                state = state.finish(id, false)
                message = "Не удалось сохранить настройку. Попробуй ещё раз."
                return
            }
            if (!next.enabled) grace = false
        }
        state = next
        message = error
    }

    var grace by mutableStateOf(preferences.getBoolean("grace", false))
        private set

    fun changeGrace(value: Boolean) {
        if (!state.enabled || state.locked) return
        if (preferences.edit().putBoolean("grace", value).commit()) grace = value
        else message = "Не удалось изменить время блокировки."
    }

    fun background() { state = state.background(SystemClock.elapsedRealtime()) }
    fun foreground() {
        grace = preferences.getBoolean("grace", false)
        state = state.foreground(SystemClock.elapsedRealtime(), grace, preferences.getBoolean("enabled", false))
    }

    fun profileDeleted() {
        if (!state.enabled && state.pending == null) return
        if (preferences.edit().clear().commit()) {
            grace = false
            state = state.reset()
            message = null
        }
    }
}
