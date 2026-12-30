package app.wetty

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

@Composable
internal fun AppLockSettings(enabled: Boolean) {
    val activity = LocalActivity.current as MainActivity
    val model = activity.appLock
    SettingsCard {
        SettingsToggle("Блокировка Wetty", model.state.enabled, enabled && model.state.pending == null) {
            activity.changeAppLock(it)
        }
        EditorialText(
            "Отпечаток пальца или код телефона при входе и после сворачивания. " +
                "На Android 9 используется код телефона. Защиту нужно включить отдельно на новом устройстве.", 15
        )
        if (model.state.enabled) {
            SettingsToggle("Блокировать через 30 секунд", model.grace, enabled && model.state.pending == null,
                model::changeGrace)
            EditorialText(if (model.grace) "При быстром возврате повторный вход не нужен."
                else "Защита срабатывает сразу после сворачивания.", 15)
        }
        model.message?.let { EditorialText(it, 15) }
        if (!activity.appLockDeviceSecure()) {
            TextButton(onClick = activity::appLockSecuritySettings, enabled = enabled) {
                Label("Настроить блокировку телефона", 16, true, Berry)
            }
        }
    }
}
