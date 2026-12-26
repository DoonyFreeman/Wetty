package app.wetty

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

internal sealed interface FloImportStep {
    data class Pick(val error: String? = null) : FloImportStep
    data object Picking : FloImportStep
    data object Busy : FloImportStep
    data class Preview(val export: FloExport, val dates: FloPreview, val status: String? = null) : FloImportStep
    data class Done(val count: Int) : FloImportStep
}

internal class FloImportViewModel : ViewModel() {
    var step: FloImportStep by mutableStateOf(FloImportStep.Pick())
        private set

    val locked get() = step == FloImportStep.Busy || step == FloImportStep.Picking

    fun reset() { step = FloImportStep.Pick() }

    fun beginPicking() { step = FloImportStep.Picking }

    fun pickerFailed() {
        step = FloImportStep.Pick("Не удалось открыть приложение «Файлы».")
    }

    fun open(uri: Uri?, resolver: ContentResolver, store: ProfileStore) {
        if (step != FloImportStep.Picking) return
        if (uri == null) {
            reset()
            return
        }
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            pickerFailed()
            return
        }
        step = FloImportStep.Busy
        viewModelScope.launch {
            step = try {
                withContext(Dispatchers.IO) {
                    val stream = resolver.openInputStream(uri) ?: throw IOException()
                    val export = stream.use(::readFloExport)
                    val profile = store.profile.first() ?: throw IOException()
                    FloImportStep.Preview(export, export.preview(profile.periods, LocalDate.now()))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: FloSizeException) {
                FloImportStep.Pick("Файл больше 16 МБ или содержит более 10 000 записей циклов.")
            } catch (error: IOException) {
                FloImportStep.Pick("Не удалось прочитать историю Flo. Выбери распакованный JSON из выгрузки Flo.")
            } catch (error: SecurityException) {
                FloImportStep.Pick("Не удалось получить доступ к файлу. Выбери его ещё раз.")
            }
        }
    }

    fun save(store: ProfileStore) {
        val preview = step as? FloImportStep.Preview ?: return
        if (preview.dates.additions.isEmpty()) return
        step = FloImportStep.Busy
        viewModelScope.launch {
            step = try {
                val current = store.importFlo(preview.export, preview.dates)
                if (current == preview.dates) {
                    FloImportStep.Done(current.additions.size)
                } else {
                    preview.copy(dates = current, status = "История изменилась. Проверь обновлённый список.")
                }
            } catch (error: IOException) {
                preview.copy(status = "Не удалось сохранить историю. Попробуй ещё раз.")
            }
        }
    }
}
