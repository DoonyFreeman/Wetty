package app.wetty

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate

internal enum class Step { Loading, Welcome, Name, Date, Today }

internal class OnboardingViewModel : ViewModel() {
    var step by mutableStateOf(Step.Welcome)
    var name by mutableStateOf("")
    var start by mutableStateOf<LocalDate?>(null)
    var error by mutableStateOf(false)
    var saving by mutableStateOf(false)
        private set

    fun reset() {
        step = Step.Welcome
        name = ""
        start = null
        error = false
    }

    fun complete(store: ProfileStore, profile: Profile) {
        if (saving) return
        saving = true
        error = false
        viewModelScope.launch {
            try {
                store.update { current -> current ?: profile }
            } catch (_: IOException) {
                error = true
            } finally {
                saving = false
            }
        }
    }
}
