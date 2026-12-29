package app.wetty

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

internal class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val installed = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
    val debug = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    var automatic by mutableStateOf(prefs.getBoolean("automatic", false))
        private set
    var checking by mutableStateOf(false)
        private set
    var status by mutableStateOf<String?>(null)
        private set
    var release by mutableStateOf<Release?>(null)
        private set
    var prompt by mutableStateOf(false)
        private set
    private var request: Job? = null

    fun dismiss() { prompt = false }

    fun consent(enabled: Boolean) {
        automatic = enabled
        prefs.edit { putBoolean("automatic", enabled) }
        if (enabled) check() else stop()
    }

    private fun stop() {
        request?.cancel()
        checking = false
        prompt = false
        release = null
        status = null
    }

    fun reset() {
        stop()
        automatic = false
        prefs.edit { clear() }
    }

    fun check(manual: Boolean = false) {
        val now = System.currentTimeMillis()
        if (checking || !manual && !checkDue(automatic, prefs.getLong("last", 0), now)) return
        prefs.edit { putLong("last", now) }
        checking = true
        prompt = false
        status = null
        release = null
        request = viewModelScope.launch {
            try {
                release = withContext(Dispatchers.IO) { latestRelease(installed) }
                if (release == null) status = "Новых версий нет."
                else prompt = !manual
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status = "Не удалось проверить обновления. Попробуй позже."
            } finally {
                if (isActive) checking = false
            }
        }
    }
}
