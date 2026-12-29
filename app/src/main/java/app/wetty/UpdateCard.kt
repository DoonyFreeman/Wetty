package app.wetty

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*

@Composable
internal fun UpdateCard(updates: UpdateViewModel, enabled: Boolean) {
    SettingsCard {
        SettingsToggle("Проверять обновления при открытии", updates.automatic, enabled, updates::consent)
        EditorialText("Автоматически — не чаще раза в сутки. При проверке GitHub видит IP-адрес. Данные дневника остаются на телефоне.", 15)
        TextButton(onClick = { updates.check(manual = true) }, enabled = enabled && !updates.checking) {
            Label(if (updates.checking) "Проверяем…" else "Проверить обновления", 16, true, Berry)
        }
        val release = updates.release
        val message = release?.let { "Доступна Wetty ${it.version}" } ?: updates.status
        if (message != null) EditorialText(message, 16, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (release != null) {
            EditorialText(updateHint(updates.debug), 15)
            if (!updates.debug) DownloadButton(release, enabled, updates::dismiss)
        }
    }
}

private fun updateHint(debug: Boolean) = if (debug)
    "Это тестовая сборка. Перед переходом на релиз создай и проверь зашифрованную копию в разделе «Перенос данных». Не удаляй приложение до подтверждения совпадения данных."
else "Скачай APK с GitHub и открой файл. Подтверди обновление в Android, не удаляя Wetty."

@Composable
internal fun UpdatePrompt(updates: UpdateViewModel) {
    val release = updates.release ?: return
    if (!updates.prompt) return
    AlertDialog(
        onDismissRequest = updates::dismiss,
        title = { Label("Доступна Wetty ${release.version}", 22, true) },
        text = { Label(updateHint(updates.debug)) },
        confirmButton = {
            if (!updates.debug) DownloadButton(release, true, updates::dismiss)
        },
        dismissButton = { TextButton(onClick = updates::dismiss) { Label("Позже", bold = true) } }
    )
}

@Composable
private fun DownloadButton(release: Release, enabled: Boolean, onOpened: () -> Unit) {
    val context = LocalContext.current
    var failed by remember(release) { mutableStateOf(false) }
    TextButton(enabled = enabled, onClick = {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, release.url.toUri()))
            onOpened()
        } catch (_: ActivityNotFoundException) {
            failed = true
        } catch (_: SecurityException) {
            failed = true
        }
    }) { Label(if (failed) "Не удалось открыть браузер. Повторить" else "Скачать APK", 16, true, Berry) }
}
