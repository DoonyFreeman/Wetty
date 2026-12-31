package app.wetty

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

@Composable
internal fun TransferDialog(store: ProfileStore, model: TransferViewModel, hasProfile: Boolean, close: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        model.exportFile(context, it)
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { model.importFile(it) }

    fun pickFile(verify: Boolean) {
        model.chooseImportFile(verify)
        try {
            importPicker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            model.pickerUnavailable()
        }
    }

    fun dismiss() {
        if (!model.locked) {
            model.reset()
            close()
        }
    }

    Dialog(
        onDismissRequest = ::dismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)
    ) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(
                Modifier.fillMaxWidth().contentEntrance(model.step::class).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EditorialText("Перенос данных", 24, Modifier.semantics { heading() }, bold = true)
                when (val step = model.step) {
                    is TransferStep.Options -> {
                        step.message?.let { TransferStatus(it) }
                        if (hasProfile) {
                            EditorialText("Копия включает профиль, историю циклов и дневника, личные заметки, настройки и закладки.", 16)
                            TransferAction("Создать копию", action = model::beginExport)
                            TransferAction("Проверить копию") { pickFile(verify = true) }
                        }
                        TransferAction("Выбрать файл копии") { pickFile(verify = false) }
                    }
                    is TransferStep.NewPassword -> {
                        EditorialText(
                            "Придумай пароль или фразу из 12–128 символов. Сохрани пароль отдельно от файла. " +
                                "Wetty не хранит пароль и не сможет его восстановить.", 16
                        )
                        TransferPasswordForm(create = true, error = step.error) { model.prepareExport(store, it) }
                    }
                    is TransferStep.Encrypted -> {
                        EditorialText("Копия зашифрована. Выбери папку вне приложения. Если выберешь облако, файл попадёт в этот сервис. После сохранения проверь копию.", 16)
                        TransferAction("Сохранить файл", enabled = !step.choosing) {
                            model.chooseExportFile()
                            try {
                                exportPicker.launch("Wetty.wetty")
                            } catch (_: ActivityNotFoundException) {
                                model.pickerUnavailable()
                            }
                        }
                    }
                    is TransferStep.EnterPassword -> {
                        if (step.verify) {
                            EditorialText("Не удаляй старую версию до проверки.", 16, bold = true)
                            EditorialText("Введи пароль ещё раз. Сравним файл с сохранёнными данными без восстановления.", 16)
                        } else {
                            EditorialText("Введи пароль, заданный при создании копии.", 16)
                        }
                        TransferPasswordForm(create = false, error = step.error, verify = step.verify) {
                            model.unlock(context, store, it)
                        }
                    }
                    is TransferStep.Preview -> {
                        val backup = step.backup
                        EditorialText("В копии есть профиль и настройки.", 16, bold = true)
                        EditorialText(
                            "Записей месячных — ${backup.profile.periods.size}\n" +
                                "Дней дневника — ${backup.diary.size}\nЗакладок — ${backup.bookmarks.size}", 16
                        )
                        if (hasProfile) {
                            EditorialText(
                                "Восстановление заменит текущий профиль и все его данные на этом телефоне.", 16, bold = true
                            )
                        }
                        EditorialText("Разрешения Android нужно настроить на новом телефоне.", 15)
                        step.error?.let { TransferStatus(it) }
                        TransferAction("Восстановить данные") { model.restore(context, store) }
                    }
                    TransferStep.Busy, is TransferStep.PickingImport -> {
                        CircularProgressIndicator(Modifier.size(24.dp))
                        TransferStatus("Подожди немного…")
                    }
                }
                TransferAction(
                    if (model.step is TransferStep.Options) "Закрыть" else "Отмена",
                    enabled = !model.locked, action = ::dismiss
                )
            }
        }
    }
}

@Composable
private fun TransferPasswordForm(create: Boolean, error: String?, verify: Boolean = false, submit: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val matches = !create || password == confirmation
    TransferPasswordField("Пароль копии", password) { password = it }
    if (create) TransferPasswordField("Повтори пароль", confirmation) { confirmation = it }
    error?.let { TransferStatus(it) }
    if (!matches && confirmation.isNotEmpty()) TransferStatus("Пароли отличаются.")
    TransferAction(
        if (create) "Зашифровать копию" else if (verify) "Проверить копию" else "Открыть копию",
        enabled = matches && password.length >= MIN_BACKUP_PASSWORD
    ) {
        val secret = password.toCharArray()
        password = ""
        confirmation = ""
        submit(secret)
    }
}

@Composable
private fun TransferPasswordField(label: String, value: String, update: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= MAX_BACKUP_PASSWORD) update(it) },
        label = { Label(label, 15) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TransferAction(text: String, enabled: Boolean = true, action: () -> Unit) {
    TextButton(onClick = action, enabled = enabled) {
        Label(text, 16, true, if (enabled) Berry else Plum.copy(alpha = .38f))
    }
}

@Composable
private fun TransferStatus(text: String) {
    EditorialText(text, 16, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, bold = true)
}
