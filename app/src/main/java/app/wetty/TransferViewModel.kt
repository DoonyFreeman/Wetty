package app.wetty

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.LocalDate

internal sealed interface TransferStep {
    data class Options(val message: String? = null) : TransferStep
    data class NewPassword(val error: String? = null) : TransferStep
    data class Encrypted(val bytes: ByteArray, val choosing: Boolean = false) : TransferStep
    data class EnterPassword(val uri: Uri, val verify: Boolean, val error: String? = null) : TransferStep
    data class Preview(val backup: WettyBackup, val error: String? = null) : TransferStep
    data class PickingImport(val verify: Boolean) : TransferStep
    data object Busy : TransferStep
}

internal class TransferViewModel : ViewModel() {
    var step: TransferStep by mutableStateOf(TransferStep.Options())
        private set

    val locked: Boolean
        get() = step == TransferStep.Busy || step is TransferStep.PickingImport ||
            (step as? TransferStep.Encrypted)?.choosing == true

    fun reset() {
        step = TransferStep.Options()
    }

    fun beginExport() {
        step = TransferStep.NewPassword()
    }

    fun chooseExportFile() {
        val file = step as? TransferStep.Encrypted ?: return
        step = file.copy(choosing = true)
    }

    fun chooseImportFile(verify: Boolean) {
        step = TransferStep.PickingImport(verify)
    }

    fun pickerUnavailable() {
        step = TransferStep.Options("Не удалось открыть приложение «Файлы».")
    }

    fun importFile(uri: Uri?) {
        val picker = step as? TransferStep.PickingImport ?: return
        step = when {
            uri == null -> TransferStep.Options()
            uri.scheme == ContentResolver.SCHEME_CONTENT -> TransferStep.EnterPassword(uri, picker.verify)
            else -> TransferStep.Options("Выбери файл через приложение «Файлы».")
        }
    }

    fun prepareExport(store: ProfileStore, password: CharArray) {
        if (step !is TransferStep.NewPassword) {
            password.fill(Char.MIN_VALUE)
            return
        }
        run(password, { failure ->
            val message = if (failure is BackupFormatException) "Копия слишком большая."
                else "Не удалось создать копию. Проверь доступ к данным."
            TransferStep.NewPassword(message)
        }) {
            TransferStep.Encrypted(store.backup().encrypt(password))
        }
    }

    fun exportFile(context: Context, uri: Uri?) {
        val file = step as? TransferStep.Encrypted ?: return
        if (!file.choosing) return
        if (uri == null) {
            step = file.copy(choosing = false)
            return
        }
        run(onError = { TransferStep.Options("Не удалось сохранить копию. Создай файл ещё раз.") }) {
            if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw IOException()
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
            output.use { it.write(file.bytes) }
            TransferStep.EnterPassword(uri, verify = true)
        }
    }

    fun unlock(context: Context, store: ProfileStore, password: CharArray) {
        val input = step as? TransferStep.EnterPassword
        if (input == null) {
            password.fill(Char.MIN_VALUE)
            return
        }
        run(password, { failure ->
            when (failure) {
                is BackupAuthenticationException -> input.copy(error = "Пароль неверный или файл повреждён.")
                is BackupVersionException -> TransferStep.Options("Эта версия файла не поддерживается.")
                is BackupFormatException -> TransferStep.Options("Файл повреждён или слишком большой.")
                else -> TransferStep.Options("Не удалось открыть файл. Выбери его ещё раз.")
            }
        }) {
            val stream = context.contentResolver.openInputStream(input.uri) ?: throw IOException()
            if (input.verify) {
                val matches = stream.use {
                    verifyWettyBackup(it, password, LocalDate.now()) { store.backup() }
                }
                TransferStep.Options(
                    if (matches) "Копия проверена. Все сохранённые данные профиля совпадают. " +
                        "Сохрани файл вне папки приложения, а пароль отдельно. После новых записей создай копию заново."
                    else "Копия открылась, но данные отличаются. Не удаляй приложение. Создай и проверь новую копию."
                )
            } else {
                TransferStep.Preview(stream.use { readWettyBackup(it, password, LocalDate.now()) })
            }
        }
    }

    fun restore(context: Context, store: ProfileStore) {
        val preview = step as? TransferStep.Preview ?: return
        run(onError = { preview.copy(error = "Не удалось восстановить данные. Попробуй ещё раз.") }) {
            store.restore(preview.backup)
            try {
                DiaryReminder.dismiss(context)
                DiaryReminder.refresh(context, store, reset = true)
            } catch (_: IOException) {
                // A later resume retries scheduling. The restored profile has already been saved.
            } catch (_: SecurityException) {
                // System permission on this device is managed separately.
            }
            val needsPermission = preview.backup.profile.preferences.diaryReminder &&
                !DiaryReminder.canNotify(context)
            TransferStep.Options(
                if (needsPermission) "Данные восстановлены. Чтобы получать напоминания, разреши уведомления в настройках Android."
                else "Данные восстановлены."
            )
        }
    }

    private fun run(
        password: CharArray? = null,
        onError: (Exception) -> TransferStep,
        action: suspend () -> TransferStep
    ) {
        step = TransferStep.Busy
        viewModelScope.launch {
            try {
                step = withContext(Dispatchers.IO) { action() }
            } catch (failure: IOException) {
                step = onError(failure)
            } catch (failure: SecurityException) {
                step = onError(failure)
            } catch (failure: IllegalArgumentException) {
                step = onError(failure)
            } catch (failure: UnsupportedOperationException) {
                step = onError(failure)
            } catch (failure: GeneralSecurityException) {
                step = onError(failure)
            } finally {
                password?.fill(Char.MIN_VALUE)
            }
        }
    }
}
