package app.wetty

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

@Composable
internal fun rememberNotificationsAllowed(): Boolean {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var allowed by remember(context) { mutableStateOf(DiaryReminder.canNotify(context)) }
    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allowed = DiaryReminder.canNotify(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return allowed
}

@Composable
internal fun NotificationSettings(
    preferences: WettyPreferences,
    enabled: Boolean,
    notificationsAllowed: Boolean,
    setPreferences: (WettyPreferences) -> Unit
) {
    val context = LocalContext.current
    val current by rememberUpdatedState(preferences)
    val update by rememberUpdatedState(setPreferences)
    var denied by rememberSaveable { mutableStateOf(false) }
    var editingTime by rememberSaveable { mutableStateOf(false) }
    var grantedNow by remember { mutableStateOf(false) }
    var pendingKind by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggle(kind: String, on: Boolean) {
        val next = if (kind == "diary") current.copy(diaryReminder = on) else {
            val reminder = CycleReminder.entries.first { it.id == kind }
            current.copy(cycleReminders = if (on) current.cycleReminders + reminder else current.cycleReminders - reminder)
        }
        update(next)
    }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        grantedNow = granted
        if (granted) pendingKind?.let { toggle(it, true) }
        pendingKind = null
    }
    val allowed = notificationsAllowed || grantedNow && DiaryReminder.canNotify(context)
    val blocked = !allowed && (denied || preferences.hasReminders)
    fun systemSettings() {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }

    fun requestToggle(kind: String, turnOn: Boolean) {
        when {
            !turnOn || allowed -> toggle(kind, turnOn)
            blocked -> systemSettings()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED -> {
                pendingKind = kind
                requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> {
                toggle(kind, true)
                systemSettings()
            }
        }
    }

    SettingsCard {
        SettingsToggle("Напоминание о дневнике", preferences.diaryReminder, enabled) {
            requestToggle("diary", it)
        }
        EditorialText("Раз в день. Если в дневнике уже есть отметки, Ветти пропустит напоминание.", 15)
    }
    SettingsCard {
        EditorialText("События цикла", 19, bold = true)
        CycleReminder.entries.filterNot { it.recurring }.forEach { reminder ->
            SettingsToggle(reminder.title, reminder in preferences.cycleReminders, enabled) {
                requestToggle(reminder.id, it)
            }
        }
        EditorialText("Даты приблизительные и совпадают с календарём. Для ожидаемого начала и фертильного окна нужен включённый прогноз и достаточная история. Уточнение окончания доступно и без прогноза.", 15)
    }
    SettingsCard {
        EditorialText("По расписанию", 19, bold = true)
        CycleReminder.entries.filter { it.recurring }.forEach { reminder ->
            SettingsToggle(reminder.title, reminder in preferences.cycleReminders, enabled) {
                requestToggle(reminder.id, it)
            }
        }
        EditorialText("Это напоминания для самопроверки. Они не отмечают приём и не заменяют будильник. Android может задержать доставку.", 15)
    }
    SettingsCard {
        EditorialText("Общее время напоминаний", 19, bold = true)
        val hour = preferences.reminderMinute / 60
        val minute = preferences.reminderMinute % 60
        if (editingTime) {
            DisposableEffect(context) {
                val dialog = TimePickerDialog(context, { _, h, m ->
                    update(current.copy(reminderMinute = h * 60 + m))
                }, hour, minute, true)
                dialog.setOnDismissListener { editingTime = false }
                dialog.show()
                onDispose {
                    dialog.setOnDismissListener(null)
                    dialog.dismiss()
                }
            }
        }
        TextButton(enabled = enabled, onClick = { editingTime = true }) {
            Label(String.format(Locale.ROOT, "Время · %02d:%02d", hour, minute), 16, true, Berry)
        }
        EditorialText("Android может доставить его позже выбранного времени.", 15)
        if (blocked) {
            EditorialText("Android сейчас блокирует уведомления Wetty.", 15, bold = true)
            TextButton(onClick = ::systemSettings) { Label("Настройки Android", 16, true, Berry) }
        }
    }
    SettingsCard {
        EditorialText("Текст уведомления", 17, bold = true)
        EditorialText("Время твоего напоминания", 16)
        EditorialText("Название события, даты и записи видны только после открытия Wetty. Пропущенные события прошлых дней не дублируются.", 15)
    }
}
