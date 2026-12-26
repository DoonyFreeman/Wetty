package app.wetty

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

internal class CycleReportViewModel : ViewModel() {
    var step by mutableStateOf<ReportStep>(ReportStep.Options())
        private set

    val locked: Boolean get() = step is ReportStep.Working || (step as? ReportStep.Preview)?.choosing == true

    fun reset(range: AnalyticsRange) {
        step = ReportStep.Options(range)
    }

    fun configure(options: ReportStep.Options) {
        if (step is ReportStep.Options) step = options.copy(error = null)
    }

    fun preview(store: ProfileStore, today: LocalDate) {
        val options = step as? ReportStep.Options ?: return
        if (options.sections.isEmpty()) return
        step = ReportStep.Working("Готовим предпросмотр…")
        viewModelScope.launch {
            step = try {
                val report = withContext(Dispatchers.IO) { store.cycleReport(options.range, today, options.sections) }
                ReportStep.Preview(options, report)
            } catch (_: IOException) {
                options.copy(error = "Не удалось прочитать записи. Попробуй ещё раз.")
            }
        }
    }

    fun edit() {
        val preview = step as? ReportStep.Preview ?: return
        if (!preview.choosing) step = preview.options
    }

    fun chooseDestination(): Boolean {
        val preview = step as? ReportStep.Preview ?: return false
        if (preview.choosing || !preview.report.hasData) return false
        step = preview.copy(choosing = true, error = null)
        return true
    }

    fun destinationUnavailable() {
        val preview = step as? ReportStep.Preview ?: return
        step = preview.copy(choosing = false, error = "На устройстве не удалось открыть выбор папки.")
    }

    fun save(context: Context, uri: Uri?) {
        val preview = step as? ReportStep.Preview
        if (preview?.choosing != true) {
            val options = step as? ReportStep.Options
            if (uri != null && options != null) {
                step = options.copy(error = "Предпросмотр уже закрыт. Подготовь отчёт заново.")
            }
            return
        }
        if (uri == null) {
            step = preview.copy(choosing = false)
            return
        }
        step = ReportStep.Working("Сохраняем PDF…")
        viewModelScope.launch {
            step = try {
                withContext(Dispatchers.IO + NonCancellable) {
                    writeReport(context, uri, preview.report)
                }
                ReportStep.Saved
            } catch (_: IOException) {
                saveError(preview)
            } catch (_: SecurityException) {
                saveError(preview)
            } catch (_: IllegalArgumentException) {
                saveError(preview)
            } catch (_: UnsupportedOperationException) {
                saveError(preview)
            }
        }
    }

    private fun saveError(preview: ReportStep.Preview) = preview.copy(
        choosing = false,
        error = "Не удалось сохранить PDF. Если в папке остался неполный файл, удали его."
    )

    private fun writeReport(context: Context, uri: Uri, report: CycleReport) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || !DocumentsContract.isDocumentUri(context, uri)) {
            throw IOException("Unsupported document URI")
        }
        val resolver = context.contentResolver
        var opened = false
        var complete = false
        try {
            val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("Document unavailable")
            opened = true
            output.use(report::writePdf)
            complete = true
        } finally {
            if (opened && !complete) {
                try {
                    DocumentsContract.deleteDocument(resolver, uri)
                } catch (_: IOException) {
                    // The provider may leave a partial document for the user to remove.
                } catch (_: RuntimeException) {
                    // Deletion is optional for document providers.
                }
            }
        }
    }
}

internal sealed interface ReportStep {
    data class Options(
        val range: AnalyticsRange = AnalyticsRange.HalfYear,
        val sections: Set<ReportSection> = defaultReportSections,
        val error: String? = null
    ) : ReportStep

    data class Preview(
        val options: Options,
        val report: CycleReport,
        val choosing: Boolean = false,
        val error: String? = null
    ) : ReportStep

    data class Working(val message: String) : ReportStep
    data object Saved : ReportStep
}
